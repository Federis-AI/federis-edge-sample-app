package com.federis.edge.sample

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.*
import com.federis.edge.DeviceHardware
import com.federis.edge.android.AndroidDeviceProfiler
import com.federis.edge.catalog.*
import kotlinx.coroutines.CancellationException
import java.io.File

/** Explicit opt-in catalog; the offline flavor has no network permission and cannot contact the Hub. */
class ModelCatalogScreen(
    private val context: Context, private val changed: () -> Unit,
    private val run: (suspend () -> Unit) -> Unit,
    private val configure: suspend (DownloadedModel, Accelerator) -> Unit,
    private val isActive: (String) -> Boolean, private val cancel: () -> Unit
) {
    private val catalog = HuggingFaceCatalog()
    val provisioner = ModelProvisioner(File(context.noBackupFilesDir, "huggingface-models"))
    private var profile: DeviceHardware? = null
    private var authorized = false
    private var runtimeOnly = true
    private var deviceOnly = true
    private val resolvedCache = linkedMapOf<String, ResolvedModel>()
    private var query = "gemma"
    private var sort = CatalogSort.DOWNLOADS
    private var modality: Modality? = null
    private var capability: ModelCapability? = null
    private var backend = Accelerator.CPU
    private val models = linkedMapOf<String, HubModel>()
    private var nextPage: String? = null
    private var resolved: ResolvedModel? = null
    private val reviewed = mutableSetOf<String>()
    private val downloads = mutableMapOf<String, DownloadedModel>()
    private var message = "No Hub requests made. Allow catalog access, then search."
    private val networkBuild = context.checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED
    fun render(parent: LinearLayout, busy: Boolean, back: () -> Unit) {
        fun text(value: String, bold: Boolean = false) = TextView(context).apply {
            this.text = value; textSize = if (bold) 18f else 14f; setPadding(12, 12, 12, 12)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            parent.addView(this)
        }
        fun button(title: String, enabled: Boolean = !busy, operation: () -> Unit) = Button(context).apply {
            this.text = title; isAllCaps = false; isEnabled = enabled; setOnClickListener { operation() }; parent.addView(this)
        }
        fun selection(values: List<String>, index: Int, select: (Int) -> Unit) = Spinner(context).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, values)
            setSelection(index); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { select(position) }
            }; parent.addView(this)
        }
        text("Find a model for this device", true)
        text("Browse public Hub weight repositories. A memory estimate is not proof of compatibility. This sample runtime accepts text requests; a model’s image/audio capabilities do not enable those inputs here.")
        button("Back to Models", operation = back)
        if (busy) button("Cancel catalog operation", enabled = true, operation = cancel)
        profile?.let { device ->
            text("CPU: ${device.cpuCores} cores · ${device.abis.joinToString()}\nRAM: ${gib(device.totalRamBytes)} GiB total / ${gib(device.availableRamBytes)} GiB available\nGPU: ${device.gpuRenderer ?: "unreported"} · GLES ${device.glesVersion shr 16}.${device.glesVersion and 65535}\nChip: ${device.soc ?: "unknown"}\nNPU: runtime/device support unverified; this bridge has no NPU execution")
        }
        button("Inspect device / refresh memory") { operation { profile = AndroidDeviceProfiler.inspect(context) } }
        parent.addView(CheckBox(context).apply {
            text = "Allow contact with Hugging Face for catalog and downloads"; isChecked = authorized; isEnabled = !busy && networkBuild
            setOnCheckedChangeListener { _, value -> authorized = value; changed() }
        })
        if (networkBuild) text(if (authorized) "Internet permission granted · Hugging Face access enabled for this screen." else "Internet permission granted. Tick Allow contact with Hugging Face above to enable Search Hub. Inference remains local.")
        if (!networkBuild) text("This offline build has no Internet permission. Use the network-enabled ML Kit build to browse/download, or import an existing file locally.")
        val search = EditText(context).apply {
            setText(query); hint = "Search model names or publishers"; isSingleLine = true; isEnabled = !busy
            filters = arrayOf(android.text.InputFilter.LengthFilter(120))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { query = s.toString(); nextPage = null }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            }); parent.addView(this)
        }
        parent.addView(CheckBox(context).apply {
            text = "Limit search to LiteRT-LM exports"; isChecked = runtimeOnly; isEnabled = !busy
            setOnCheckedChangeListener { _, value -> if (runtimeOnly != value) { runtimeOnly = value; nextPage = null; changed() } }
        })
        parent.addView(CheckBox(context).apply {
            text = "Show only estimated-fit candidates for this device/backend"; isChecked = deviceOnly; isEnabled = !busy
            setOnCheckedChangeListener { _, value -> if (deviceOnly != value) { deviceOnly = value; nextPage = null; changed() } }
        })
        text("Sort by")
        selection(listOf("Downloads", "Likes", "Name", "Newest", "Smallest file (after details)"), sort.ordinal) {
            val value = CatalogSort.entries[it]; if (sort != value) { sort = value; nextPage = null; changed() }
        }
        text("Model modalities · publisher claims")
        selection(listOf("All") + Modality.entries.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }, modality?.ordinal?.plus(1) ?: 0) {
            val value = if (it == 0) null else Modality.entries[it - 1]; if (modality != value) { modality = value; changed() }
        }
        text("Model capabilities · publisher claims")
        selection(listOf("All") + ModelCapability.entries.map { it.name.lowercase().replace('_', ' ') }, capability?.ordinal?.plus(1) ?: 0) {
            val value = if (it == 0) null else ModelCapability.entries[it - 1]; if (capability != value) { capability = value; changed() }
        }
        text("Selected execution backend")
        selection(listOf("CPU", "GPU (requires a compatible driver/model)", "NPU (not implemented in this runtime)"), backend.ordinal) {
            val value = Accelerator.entries[it]; if (backend != value) { backend = value; changed() }
        }
        fun fetch(next: Boolean) {
            query = search.text.toString()
            operation {
                if (!networkBuild || !authorized) throw CatalogException(CatalogReason.NETWORK_NOT_AUTHORIZED)
                profile = AndroidDeviceProfiler.inspect(context)
                if (!next) { models.clear(); resolved = null; resolvedCache.clear() }
                if (deviceOnly) {
                    val page = catalog.listDeviceModels(profile!!, RuntimeSupport.LITERT_TEXT, backend, authorized,
                        CatalogQuery(query, runtimeOnly, sort = sort, limit = 8), if (next) nextPage else null)
                    page.models.forEach { entry ->
                        models[entry.model.id] = entry.model
                        resolvedCache[entry.model.id] = ResolvedModel(entry.model, entry.assessments.map { it.artifact })
                    }
                    nextPage = page.nextPage
                } else {
                    val page = catalog.listModels(CatalogQuery(query, runtimeOnly, sort = sort), authorized, if (next) nextPage else null)
                    page.models.forEach { models[it.id] = it }; nextPage = page.nextPage
                }
                while (models.size > 200) { val id = models.keys.first(); models.remove(id); resolvedCache.remove(id) }
                message = "Loaded ${models.size} repositories. Filters apply to these loaded results; more pages are available when shown. Open details for authoritative file size, hash and device assessment."
            }
        }
        button("Search Hub", !busy && networkBuild && authorized) { fetch(false) }
        button("Load next page", !busy && networkBuild && authorized && nextPage != null) { fetch(true) }
        text(message)
        if (deviceOnly && models.isEmpty()) text("No candidates loaded. Unload the current model to free RAM, search other names, load more pages or turn off estimated-fit filtering. Unsupported runtimes are not silently substituted.")
        val filtered = DeviceModelMatcher.filterAndSort(models.values.toList(), modality, capability, sort)
        if (models.isNotEmpty() && filtered.isEmpty()) text("No loaded results match these filters. Missing metadata stays unknown; try All, another query or more pages.")
        for (model in filtered) {
            text(model.id, true)
            text("${model.capabilities.joinToString { it.name.lowercase().replace('_', ' ') }}\n${model.modalities.joinToString { it.name.lowercase() }} · License: ${model.license ?: "unknown"}${if (model.gated) " · gated" else ""}")
            button("Details · ${model.id}", !busy && networkBuild) {
                operation {
                    resolved = null
                    if (!authorized) throw CatalogException(CatalogReason.NETWORK_NOT_AUTHORIZED)
                    resolved = resolvedCache[model.id] ?: catalog.resolveModel(model.id, authorized, model.revision)
                    models[model.id] = resolved!!.model
                    message = "Metadata pinned to ${resolved!!.model.revision}. Publisher/base-model modalities are claims, not compiled artifact verification."
                }
            }
        }
        resolved?.let { details ->
            text("Artifacts · ${details.model.id}", true)
            button("Read publisher model card and license") {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/${details.model.id}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            val device = profile
            if (device == null) text("Inspect device before assessing files.")
            else {
                val assessments = details.artifacts.map { DeviceModelMatcher.assess(it, device, RuntimeSupport.LITERT_TEXT, backend) }
                if (assessments.size > 50) text("Showing the first 50 artifacts. This repository has many variants/shards; select a smaller deployable export or use the SDK API for the full bounded metadata list.")
                for (assessment in DeviceModelMatcher.sortAssessments(assessments, sort).take(50)) {
                    val file = assessment.artifact
                    text(file.filename, true)
                    text("${gib(file.sizeBytes)} GiB download · ${assessment.status.name.lowercase().replace('_', ' ')}\nEstimated RAM: ${assessment.estimatedRamBytes?.let(::gib) ?: "unknown"} GiB\n${assessment.reasons.joinToString("\n")}\nRevision: ${file.revision}\nSHA-256: ${file.sha256}")
                    parent.addView(CheckBox(context).apply {
                        text = "I reviewed license ${file.license ?: "unknown"} for this revision and file"
                        isChecked = file.identity in reviewed; isEnabled = !busy && file.license != null
                        setOnCheckedChangeListener { _, checked -> if (checked) reviewed.add(file.identity) else reviewed.remove(file.identity); changed() }
                    })
                    val selectable = assessment.status in setOf(FitStatus.CANDIDATE, FitStatus.NEEDS_MEMORY) && !file.gated
                    button("Download selected file", !busy && networkBuild && authorized && selectable && file.identity in reviewed) {
                        operation {
                            val consent = ModelDownloadConsent(authorized, file.identity in reviewed, file.repository, file.revision, file.sha256, file.license)
                            message = "Preparing transfer / verifying cache · ${gib(file.sizeBytes)} GiB"; changed()
                            var last = -1L
                            val downloaded = provisioner.downloadModel(file, consent) { progress ->
                                if (progress.completedBytes - last >= 16L * 1024 * 1024 || progress.completedBytes == progress.totalBytes) {
                                    last = progress.completedBytes
                                    message = "${if (progress.resumed) "Resuming" else "Downloading"}: ${progress.completedBytes / 1_048_576} / ${progress.totalBytes / 1_048_576} MiB"
                                    changed()
                                }
                            }
                            downloads[file.identity] = downloaded
                            message = "Download verified. Select Configure to load and authorize this exact model; inference stays offline."
                        }
                    }
                    downloads[file.identity]?.let { downloaded ->
                        button("Configure and use selected model", !busy && selectable) {
                            android.app.AlertDialog.Builder(context).setTitle("Configure this model?")
                                .setMessage("${file.repository}\n${file.filename}\nBackend: $backend\n\nUnload the current model, recheck RAM and integrity, load this file, then sign a model-specific catalog route. Existing guards, limits and policy expiry remain. A catalog route must already be allowed by policy. Demo signing only.")
                                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Configure") { _, _ ->
                                    val selectedBackend = backend
                                    operation { configure(downloaded, selectedBackend); profile = AndroidDeviceProfiler.inspect(context); message = "Configured · ${file.repository} · $selectedBackend. Use Try SDK or Memes through the governed route." }
                                }.show()
                        }
                        button("Delete downloaded file", !busy && !isActive(file.identity)) {
                            operation { provisioner.removeModel(downloaded); downloads.remove(file.identity); message = "Downloaded file deleted. Unload an active runtime from Models before deleting its file." }
                        }
                    }
                    if (file.gated) text("This file is gated. Accept publisher terms and supply host-resolved Hub credentials through the SDK, or import a legally obtained file. The sample has no embedded credential.")
                }
                if (details.artifacts.isEmpty()) text("No downloadable weight file with pinned SHA-256 and size metadata. No unverified file is downloaded.")
            }
        }
    }
    private fun operation(action: suspend () -> Unit) = run {
        try { action() }
        catch (e: CancellationException) { message = "Operation cancelled; incomplete downloads are not configured."; throw e }
        catch (e: CatalogException) { message = "Catalog operation denied: ${e.reason.name}" }
        catch (_: Exception) { message = "Operation failed. No unverified model was configured." }
    }
    private fun gib(bytes: Long) = String.format(java.util.Locale.ROOT, "%.2f", bytes / 1_073_741_824.0)
}
