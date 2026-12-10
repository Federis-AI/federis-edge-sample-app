package com.federis.edge.sample

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.widget.*
import com.federis.edge.DeviceHardware
import com.federis.edge.android.AndroidDeviceProfiler
import com.federis.edge.catalog.*
import kotlinx.coroutines.CancellationException
import java.io.File

/** Explicit opt-in catalog; the offline flavor has no network permission and cannot contact the Hub. */
class ModelCatalogScreen(
    private val context: Context, private val performance: DevicePerformance, private val changed: () -> Unit,
    private val run: (suspend () -> Unit) -> Unit,
    private val configure: suspend (DownloadedModel, Accelerator) -> Unit,
    private val isActive: (String) -> Boolean, private val cancel: () -> Unit
) {
    private val style = Ui(context)
    private val hubToken = HubTokenStore(context)
    private val catalog = HuggingFaceCatalog(credentials = hubToken)
    val provisioner = ModelProvisioner(File(context.noBackupFilesDir, "huggingface-models"), credentials = hubToken)
    private var scanned = 0
    private var exhausted = false
    private var profile: DeviceHardware? = null
    private var authorized = false
    private var runtimeOnly = true
    private var deviceOnly = true
    private var rankByFit = true
    private var showFilters = false
    private val resolvedCache = linkedMapOf<String, ResolvedModel>()
    private var query = ""
    private var shown = 0
    private var sort = CatalogSort.DOWNLOADS
    private var modality: Modality? = null
    private var capability: ModelCapability? = null
    private var backend = Accelerator.CPU
    private val models = linkedMapOf<String, HubModel>()
    private var nextPage: String? = null
    private var resolved: ResolvedModel? = null
    private val reviewed = mutableSetOf<String>()
    private val downloads = mutableMapOf<String, DownloadedModel>()
    private var message = "No Hub requests made. Allow access to Hugging Face, then search."
    private val networkBuild = context.checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED

    /** Called when the screen is opened: reads local device facts only (no network, no model). */
    fun opened() { if (profile == null) operation { profile = AndroidDeviceProfiler.inspect(context) } }

    fun render(parent: LinearLayout, busy: Boolean, back: () -> Unit) {
        val ink = style.ink; val muted = style.muted
        fun LinearLayout.text(value: String, size: Float = 14f, color: Int = muted, bold: Boolean = false) =
            style.label(value, size, color, bold).also { addView(it) }
        fun LinearLayout.button(title: String, enabled: Boolean = !busy, secondary: Boolean = false, operation: () -> Unit) =
            style.button(title, enabled, secondary, operation).also { addView(it) }
        fun LinearLayout.caption(value: String) = text(value, 12f, ink, true).apply { setPadding(0, style.dp(10), 0, 0) }
        fun LinearLayout.selection(values: List<String>, index: Int, select: (Int) -> Unit) = Spinner(context, Spinner.MODE_DIALOG).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, values)
            setSelection(index); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { select(position) }
            }; this@selection.addView(this)
        }
        fun LinearLayout.check(title: String, value: Boolean, enabled: Boolean = !busy, assign: (Boolean) -> Unit) =
            addView(CheckBox(context).apply { text = title; isChecked = value; isEnabled = enabled; setOnCheckedChangeListener { _, it -> assign(it) } })

        val header = style.card(parent)
        header.text(context.getString(R.string.open_model_catalog), 25f, ink, true)
        header.text("Search LiteRT-LM models, see which run well on this phone and download one. Inference always stays on this device.")
        header.button("Back to Models", secondary = true, operation = back)
        if (!networkBuild) {
            header.text("This offline build has no Internet permission, so it cannot contact Hugging Face. Install the online build, or import a model file from Models.", color = ink)
            return
        }

        // This device: one compact summary with the speed calibration next to it.
        val device = profile
        val thisDevice = style.card(parent)
        thisDevice.text("This device", 18f, ink, true)
        thisDevice.text(device?.let {
            "CPU: ${it.cpuCores} cores · ${it.abis.firstOrNull() ?: "unknown ABI"}\nRAM: ${gib(it.totalRamBytes)} GiB total · ${gib(it.availableRamBytes)} GiB free\n" +
                "GPU: ${it.gpuRenderer ?: "unreported"} · GLES ${it.glesVersion shr 16}.${it.glesVersion and 65535}" + (it.soc?.let { soc -> " · $soc" } ?: "")
        } ?: "Reading device memory and processor…", color = ink)
        val calibration = performance.profile()
        thisDevice.text((if (calibration == null) "Speed not measured yet. Measure once so results show expected tokens per second." else
            "Memory speed ${"%.1f".format(java.util.Locale.ROOT, calibration.memoryBandwidthBytesPerSecond / 1e9)} GB/s · ${performance.measured().size} model(s) timed on this phone") +
            (if (performance.throttled()) "\nPhone is warm, so expected speeds are lowered." else ""), 12f)
        style.row(thisDevice,
            style.button(if (calibration == null) "Measure speed" else "Measure again", !busy) {
                operation { performance.calibrate(); message = "Device speed measured. No network or model was used." }
            },
            style.button("Refresh memory", !busy, secondary = true) { operation { profile = AndroidDeviceProfiler.inspect(context) } })

        // Access: consent and optional token, kept short.
        val access = style.card(parent)
        access.text("Hugging Face access", 18f, ink, true)
        access.check("Allow this app to contact Hugging Face", authorized, !busy) { authorized = it; changed() }
        val stored = hubToken.hint()
        if (stored != null) {
            access.text("Access token $stored saved, encrypted on this device and sent only to huggingface.co.", 12f)
            access.button("Remove token", !busy, secondary = true) { hubToken.clear(); message = "Token removed."; changed() }
        } else {
            access.text("Optional read-only access token: raises rate limits and allows gated models.", 12f)
            val tokenField = EditText(context).apply {
                hint = "Paste access token"; isSingleLine = true; isEnabled = !busy
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                filters = arrayOf(android.text.InputFilter.LengthFilter(4096))
            }
            access.addView(tokenField)
            access.button("Save token", !busy, secondary = true) {
                val value = tokenField.text.toString(); tokenField.text.clear()
                message = try { hubToken.save(value); "Token saved." } catch (_: Exception) { "Token not saved: paste the full token." }
                changed()
            }
        }

        // Search: query, scope and one button. Advanced filters are folded away.
        val searchCard = style.card(parent)
        searchCard.text("Search", 18f, ink, true)
        val search = EditText(context).apply {
            setText(query); hint = "Search by name or publisher (blank = all)"; isSingleLine = true; isEnabled = !busy
            filters = arrayOf(android.text.InputFilter.LengthFilter(120))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { query = s.toString(); nextPage = null; exhausted = false }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        }
        searchCard.addView(search)
        searchCard.caption("Show")
        style.segmented(searchCard, listOf("Device fit", "All"), if (deviceOnly) 0 else 1, !busy) {
            val value = it == 0; if (deviceOnly != value) { deviceOnly = value; nextPage = null; exhausted = false; changed() }
        }
        searchCard.text(if (deviceOnly) "Only models estimated to fit this device's memory." else "Every matching model, whether or not it fits.", 12f)
        searchCard.button(if (showFilters) "Hide filters" else "More filters", !busy, secondary = true) { showFilters = !showFilters; changed() }
        if (showFilters) {
            searchCard.check("Only LiteRT-LM exports (runnable here)", runtimeOnly) { if (runtimeOnly != it) { runtimeOnly = it; nextPage = null; changed() } }
            searchCard.check("Put models that run best on this device first", rankByFit) { if (rankByFit != it) { rankByFit = it; changed() } }
            searchCard.caption("Sort by")
            searchCard.selection(listOf("Downloads", "Likes", "Name", "Newest", "Smallest file (after details)"), sort.ordinal) {
                val value = CatalogSort.entries[it]; if (sort != value) { sort = value; nextPage = null; changed() }
            }
            searchCard.caption("Run on")
            searchCard.selection(listOf("CPU", "GPU (needs a compatible driver and model)", "NPU (not available in this runtime)"), backend.ordinal) {
                val value = Accelerator.entries[it]; if (backend != value) { backend = value; changed() }
            }
            searchCard.caption("Modality (publisher claim)")
            searchCard.selection(listOf("All") + Modality.entries.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }, modality?.ordinal?.plus(1) ?: 0) {
                val value = if (it == 0) null else Modality.entries[it - 1]; if (modality != value) { modality = value; changed() }
            }
            searchCard.caption("Capability (publisher claim)")
            searchCard.selection(listOf("All") + ModelCapability.entries.map { it.name.lowercase().replace('_', ' ') }, capability?.ordinal?.plus(1) ?: 0) {
                val value = if (it == 0) null else ModelCapability.entries[it - 1]; if (capability != value) { capability = value; changed() }
            }
            searchCard.text("This sample sends text only; image or audio capabilities are not used.", 12f)
        }

        fun visible(source: Map<String, HubModel> = models) = DeviceModelMatcher.filterAndSort(source.values.toList(), modality, capability, sort).size
        /**
         * Shows [RESULTS_PER_PRESS] results per press. Hub pages are fetched into a staging buffer and the screen is updated
         * once, when the batch is complete (or the search ends or is cancelled); results never appear one by one.
         * Extra results from a page wait for the next press.
         */
        fun fetch(next: Boolean) {
            query = search.text.toString().trim()
            if (next && visible() >= shown + RESULTS_PER_PRESS) { shown += RESULTS_PER_PRESS; message = status(visible()); changed(); return }
            if (!next) { models.clear(); resolved = null; resolvedCache.clear(); scanned = 0; exhausted = false; nextPage = null; shown = 0 }
            operation {
                if (!authorized) throw CatalogException(CatalogReason.NETWORK_NOT_AUTHORIZED)
                profile = AndroidDeviceProfiler.inspect(context)
                val staged = LinkedHashMap(models); val stagedResolved = LinkedHashMap(resolvedCache)
                val target = shown + RESULTS_PER_PRESS
                var cursor = if (next) nextPage else null
                var first = !next
                try {
                    while (visible(staged) < target && staged.size < MAX_LOADED && (cursor != null || first)) {
                        first = false
                        if (deviceOnly) {
                            val page = catalog.listDeviceModels(profile!!, RuntimeSupport.LITERT_TEXT, backend.takeIf { it != Accelerator.NPU } ?: Accelerator.CPU,
                                authorized, CatalogQuery(query, runtimeOnly, sort = sort, limit = 8), cursor)
                            page.models.forEach { entry ->
                                staged[entry.model.id] = entry.model
                                stagedResolved[entry.model.id] = ResolvedModel(entry.model, entry.assessments.map { it.artifact })
                            }
                            scanned += 8; cursor = page.nextPage
                        } else {
                            val page = catalog.listModels(CatalogQuery(query, runtimeOnly, sort = sort, limit = 20), authorized, cursor)
                            page.models.forEach { staged[it.id] = it }; scanned += 20; cursor = page.nextPage
                        }
                        nextPage = cursor; exhausted = cursor == null
                        message = "Searching… checked about $scanned repositories"; changed()
                    }
                } finally {
                    // Publish the whole batch at once; a cancelled search keeps what it already fetched.
                    models.clear(); models.putAll(staged); resolvedCache.clear(); resolvedCache.putAll(stagedResolved)
                    shown = target; message = status(visible())
                }
            }
        }
        searchCard.button("Search Hugging Face", !busy && authorized) { fetch(false) }
        if (!authorized) searchCard.text("Tick Allow this app to contact Hugging Face to search.", 12f)
        if (busy) searchCard.button("Cancel", enabled = true, secondary = true, operation = cancel)
        searchCard.text(message, 13f, style.accent)

        // Results: one card per repository; its files open inline under it.
        val best = if (device == null) emptyMap() else models.keys.associateWith { id ->
            resolvedCache[id]?.let { recommend(it.artifacts, device).firstOrNull() } }
        val filtered = DeviceModelMatcher.filterAndSort(models.values.toList(), modality, capability, sort).let { list ->
            if (rankByFit && device != null) list.sortedBy { best[it.id]?.tier?.ordinal ?: RecommendationTier.UNKNOWN.ordinal } else list }
        if (models.isNotEmpty()) parent.addView(style.label("Results · showing ${minOf(shown, filtered.size)}${if (exhausted) " of ${filtered.size}" else ""}", 18f, ink, true).apply { setPadding(style.dp(4), style.dp(4), 0, style.dp(4)) })
        if (exhausted && deviceOnly && models.isEmpty() && message.startsWith("All matching"))
            style.card(parent).text("Nothing found that fits this device. Unload the current model to free memory, try another name, or show All models.", color = ink)
        if (models.isNotEmpty() && filtered.isEmpty())
            style.card(parent).text("No loaded results match these filters. Unknown metadata stays unknown; clear a filter or load more.", color = ink)
        for (model in filtered.take(shown)) {
            val item = style.card(parent)
            item.text(model.id, 16f, ink, true)
            if (device != null) item.addView(pill(best[model.id], resolvedCache[model.id] == null))
            item.text(listOfNotNull(
                model.capabilities.joinToString { it.name.lowercase().replace('_', ' ') }.ifEmpty { null },
                "License: ${model.license ?: "unknown"}" + if (model.gated) " · gated" else ""
            ).joinToString("\n"), 12f)
            val open = resolved?.model?.id == model.id
            item.button(if (open) "Hide files" else "View files", !busy, secondary = true) {
                if (open) { resolved = null; changed() } else operation {
                    resolved = null
                    if (!authorized) throw CatalogException(CatalogReason.NETWORK_NOT_AUTHORIZED)
                    resolved = resolvedCache[model.id] ?: catalog.resolveModel(model.id, authorized, model.revision)
                    resolvedCache[model.id] = resolved!!; models[model.id] = resolved!!.model
                    message = "Files for ${model.id} pinned to revision ${resolved!!.model.revision?.take(12)}."
                }
            }
            if (open) files(item, resolved!!, device, busy)
        }
        if (models.isNotEmpty()) {
            if (filtered.size > shown || (nextPage != null && !exhausted))
                parent.addView(style.button("Load ${RESULTS_PER_PRESS} more", !busy && authorized, secondary = true) { fetch(true) })
            parent.addView(style.label(message, 13f, style.accent))
        }
    }

    /** Downloadable files of one repository, best fit first, rendered inside that repository's card. */
    private fun files(item: LinearLayout, details: ResolvedModel, device: DeviceHardware?, busy: Boolean) {
        val ink = style.ink; val muted = style.muted
        fun text(value: String, size: Float = 13f, color: Int = muted, bold: Boolean = false) = style.label(value, size, color, bold).also { item.addView(it) }
        fun button(title: String, enabled: Boolean, secondary: Boolean = false, operation: () -> Unit) = style.button(title, enabled, secondary, operation).also { item.addView(it) }
        button("Model card and license", true, secondary = true) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/${details.model.id}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        if (details.artifacts.isEmpty()) { text("No downloadable file with a pinned SHA-256 and size. Unverified files are never downloaded.", color = ink); return }
        if (device == null) { text("Reading this device… tap Refresh memory if this stays.", color = ink); return }
        val ranked = recommend(details.artifacts, device).associateBy { it.artifact.sha256 }
        val assessments = details.artifacts.map { DeviceModelMatcher.assess(it, device, RuntimeSupport.LITERT_TEXT, backend) }
            .let { list -> if (rankByFit && sort != CatalogSort.SMALLEST) list.sortedBy { ranked[it.artifact.sha256]?.tier?.ordinal ?: RecommendationTier.UNSUPPORTED.ordinal } else list }
        val shown = DeviceModelMatcher.sortAssessments(assessments, sort).take(50)
        if (assessments.size > shown.size) text("Showing the first ${shown.size} of ${assessments.size} files.", 12f)
        val token = hubToken.hint() != null
        for (assessment in shown) {
            val file = assessment.artifact
            style.divider(item)
            text(file.filename, 14f, ink, true)
            val rated = ranked[file.sha256]
            item.addView(pill(rated, false))
            text("${gib(file.sizeBytes)} GiB download · needs about ${assessment.estimatedRamBytes?.let(::gib) ?: "?"} GiB RAM · ${assessment.status.name.lowercase().replace('_', ' ')}", color = ink)
            val notes = (rated?.reasons.orEmpty().filter { "tokens/s" in it || "measure" in it || "throttled" in it || "driver" in it || "calibrated" in it } + assessment.reasons)
            if (notes.isNotEmpty()) text(notes.joinToString("\n"), 12f)
            text("Revision ${file.revision} · SHA-256 ${file.sha256}", 10f).apply { setTextIsSelectable(true) }
            if (file.gated) text(if (token) "Gated: accept the publisher's terms on Hugging Face first; your saved token is used for the download."
                else "Gated: save an access token above after accepting the publisher's terms on Hugging Face.", 12f, ink)
            item.addView(CheckBox(context).apply {
                text = "I reviewed license ${file.license ?: "unknown"} for this file"
                isChecked = file.identity in reviewed; isEnabled = !busy && file.license != null
                setOnCheckedChangeListener { _, checked -> if (checked) reviewed.add(file.identity) else reviewed.remove(file.identity); changed() }
            })
            val selectable = assessment.status in setOf(FitStatus.CANDIDATE, FitStatus.NEEDS_MEMORY) && (!file.gated || token)
            val downloaded = downloads[file.identity]
            if (downloaded == null) button("Download · ${gib(file.sizeBytes)} GiB", !busy && authorized && selectable && file.identity in reviewed) {
                operation {
                    val consent = ModelDownloadConsent(authorized, file.identity in reviewed, file.repository, file.revision, file.sha256, file.license)
                    message = "Preparing download / checking cache · ${gib(file.sizeBytes)} GiB"; changed()
                    var last = -1L
                    val result = provisioner.downloadModel(file, consent) { progress ->
                        if (progress.completedBytes - last >= 16L * 1024 * 1024 || progress.completedBytes == progress.totalBytes) {
                            last = progress.completedBytes
                            message = "${if (progress.resumed) "Resuming" else "Downloading"}: ${progress.completedBytes / 1_048_576} / ${progress.totalBytes / 1_048_576} MiB"
                            changed()
                        }
                    }
                    downloads[file.identity] = result
                    message = "Download verified. Tap Use this model to load it; inference stays offline."
                }
            } else style.row(item,
                style.button("Use this model", !busy && selectable) {
                    android.app.AlertDialog.Builder(context).setTitle("Use this model?")
                        .setMessage("${file.repository}\n${file.filename}\nRun on: $backend\n\nThe current model is unloaded, memory and file integrity are rechecked, then this exact file is loaded and given a signed catalog route. Existing guards, limits and policy expiry still apply. Demo signing only.")
                        .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Use model") { _, _ ->
                            val selectedBackend = backend
                            operation { configure(downloaded, selectedBackend); profile = AndroidDeviceProfiler.inspect(context); message = "Now using ${file.repository} on $selectedBackend. Try it from Try SDK or Tools." }
                        }.show()
                },
                style.button("Delete file", !busy && !isActive(file.identity), secondary = true) {
                    operation { provisioner.removeModel(downloaded); downloads.remove(file.identity); message = "Downloaded file deleted. Unload a model from Models before deleting its file." }
                })
        }
    }

    private fun status(total: Int): String {
        val showing = minOf(shown, total)
        return if (exhausted && showing >= total) "All matching repositories searched: $total results." +
            (if (deviceOnly) " Only repositories with a file estimated to fit this device on $backend are listed." else "")
        else "Showing $showing results. Load more for the next $RESULTS_PER_PRESS."
    }
    private fun operation(action: suspend () -> Unit) = run {
        try { action() }
        catch (e: CancellationException) { message = "Cancelled. Incomplete downloads are never used."; throw e }
        catch (e: CatalogException) { message = "Hugging Face request denied: ${e.reason.name}" }
        catch (_: Exception) { message = "Request failed. Check the connection and try again; no unverified model was used." }
    }
    private fun recommend(artifacts: List<ModelArtifact>, device: DeviceHardware): List<ModelRecommendation> =
        ModelRecommender.recommend(artifacts, device, RuntimeSupport.LITERT_TEXT, performance.profile(), performance.measured(), performance.throttled())
            .filter { it.backend == backend }
    private fun pill(value: ModelRecommendation?, needsFiles: Boolean): TextView {
        val (label, background, foreground) = when (value?.tier) {
            RecommendationTier.SMOOTH -> Triple("Runs smoothly", Color.rgb(220, 243, 233), style.accent)
            RecommendationTier.USABLE -> Triple("Usable, slower", Color.rgb(253, 241, 214), Color.rgb(138, 94, 0))
            RecommendationTier.TOO_HEAVY -> Triple("Too heavy for this device", Color.rgb(252, 228, 228), Color.rgb(165, 40, 40))
            RecommendationTier.UNSUPPORTED -> Triple("Not supported on $backend", Color.rgb(252, 228, 228), Color.rgb(165, 40, 40))
            RecommendationTier.UNKNOWN, null -> Triple(if (needsFiles) "Fit unknown · view files to check" else "Fit unknown", style.soft, style.muted)
        }
        val speed = value?.tokensPerSecond?.let { " · ~${"%.0f".format(java.util.Locale.ROOT, it)} tokens/s" }.orEmpty()
        val evidence = when (value?.evidence) { PerformanceEvidence.MEASURED_ON_DEVICE -> " measured"; PerformanceEvidence.ESTIMATED -> " est."; null -> "" }
        return style.pill("$label$speed$evidence · $backend", background, foreground)
    }
    private companion object { const val RESULTS_PER_PRESS = 10; const val MAX_LOADED = 1000 }
    private fun gib(bytes: Long) = String.format(java.util.Locale.ROOT, "%.2f", bytes / 1_073_741_824.0)
}
