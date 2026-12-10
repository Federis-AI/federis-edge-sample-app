package com.federis.edge.sample

import com.federis.edge.catalog.*

/** Discovery is inclusive. Only separate, existing admission checks authorize loading. */
data class CatalogDiscoveryPage(val entries: List<DeviceModelEntry>, val errors: Map<String, CatalogReason>)
object CatalogPresentation {
    suspend fun resolvePage(models: List<HubModel>, resolve: suspend (HubModel) -> ResolvedModel,
                            assess: (ModelArtifact) -> ModelAssessment): CatalogDiscoveryPage {
        require(models.size <= 8)
        val entries = mutableListOf<DeviceModelEntry>()
        val errors = linkedMapOf<String, CatalogReason>()
        for (model in models) {
            try {
                val details = resolve(model)
                entries.add(DeviceModelEntry(details.model, details.artifacts.map(assess)))
            } catch (e: CatalogException) {
                // A repository failure does not erase other safe metadata results.
                // No artifacts means there is nothing authorized for download/loading.
                entries.add(DeviceModelEntry(model, emptyList()))
                errors[model.id] = e.reason
            }
        }
        return CatalogDiscoveryPage(rank(entries), errors)
    }

    fun rank(entries: List<DeviceModelEntry>): List<DeviceModelEntry> = entries.sortedWith(
        compareBy<DeviceModelEntry> { entry -> entry.assessments.minOfOrNull { score(it.status) } ?: 3 }
            .thenBy { entry -> entry.assessments.filter { it.status == FitStatus.CANDIDATE }.minOfOrNull { it.estimatedRamBytes ?: Long.MAX_VALUE } ?: Long.MAX_VALUE })
    private fun score(status: FitStatus): Int = when (status) {
        FitStatus.CANDIDATE -> 0
        FitStatus.NEEDS_MEMORY -> 1
        FitStatus.UNKNOWN -> 2
        FitStatus.UNSUPPORTED -> 3
    }
    fun summary(assessments: List<ModelAssessment>): String = when {
        assessments.any { it.status == FitStatus.CANDIDATE } -> "Estimated-fit option available · actual loading still needs verification"
        assessments.any { it.status == FitStatus.NEEDS_MEMORY } -> "More free memory needed · shown for discovery, not ready to load"
        assessments.any { it.status == FitStatus.UNKNOWN } -> "Compatibility unknown · publisher/runtime verification needed"
        assessments.isEmpty() -> "No pinned downloadable artifacts found"
        else -> "No supported artifact for this backend · inspect details for reasons"
    }
}
