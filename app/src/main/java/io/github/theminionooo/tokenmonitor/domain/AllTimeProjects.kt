package io.github.theminionooo.tokenmonitor.domain

/** One device's all-time projects as the Hub publishes them in pages. */
internal data class ProjectPublication(val deviceId: String, val revision: String)

internal data class AllTimeProjects(val projects: List<ProjectUsage>, val complete: Boolean)

internal fun HubStats.projectPublications(): List<ProjectPublication> = devices.mapNotNull { device ->
    if (!device.allTimeProjectsOmitted || device.allTimeProjectsIncomplete || !device.projectsEnabled) null
    else allTimeProjectRevisions[device.id]?.let { ProjectPublication(device.id, it) }
}

/**
 * The Hub's own list leaves out every device whose projects are paged. [pages] adds them back, by device.
 * A project worked on from two computers becomes one row again, as in the Hub's list.
 */
internal fun HubStats.allTimeProjects(pages: Map<String, List<ProjectUsage>>): AllTimeProjects {
    val listed = periods["allTime"]?.projects.orEmpty()
    if (!projectsIncomplete) return AllTimeProjects(listed, true)
    val paged = devices.filter { it.allTimeProjectsOmitted && it.id in pages }
    val merged = LinkedHashMap<String, ProjectUsage>()
    (listed + paged.flatMap { pages.getValue(it.id) }).forEach { project ->
        merged.merge(project.label.ifBlank { project.id }.trim().lowercase(), project) { first, second ->
            first.copy(
                totalTokens = first.totalTokens + second.totalTokens,
                costUsd = first.costUsd + second.costUsd,
                sessionCount = first.sessionCount + second.sessionCount,
                clients = first.clients.plusCounts(second.clients),
                models = first.models.plusCounts(second.models),
                unpricedTokens = first.unpricedTokens + second.unpricedTokens,
            )
        }
    }
    // Something is missing until the pages account for it.
    val complete = paged.isNotEmpty() && devices.none { device ->
        device.allTimeProjectsIncomplete || (device.allTimeProjectsOmitted && device.id !in pages) ||
            (!device.projectsEnabled && (device.periods["allTime"]?.totalTokens ?: 0) > 0)
    }
    return AllTimeProjects(merged.values.toList(), complete)
}

private fun Map<String, Long>.plusCounts(other: Map<String, Long>): Map<String, Long> =
    toMutableMap().also { sum -> other.forEach { (key, value) -> sum.merge(key, value, Long::plus) } }
