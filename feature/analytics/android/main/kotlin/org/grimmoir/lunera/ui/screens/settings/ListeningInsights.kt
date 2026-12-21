package org.grimmoir.lunera.ui.screens.settings

import java.time.LocalDate
import java.time.LocalDateTime

internal data class Listen(
    val id: String, val title: String, val at: LocalDateTime, val ms: Long,
    val folderId: String?, val folder: String?, val artists: List<String>, val backdrop: String?,
)

internal data class Rotation(val name: String, val plays: Int, val ms: Long, val detail: String? = null)
internal data class ActivityCell(val ms: Long, val track: String?)
internal data class Insights(
    val ms: Long, val plays: Int, val tracks: Int, val streak: Int, val peak: Int?,
    val cells: List<ActivityCell>, val rotation: List<List<Rotation>>,
    val backdrop: Rotation?, val pairedTime: Long,
)

// Attribute each recorded listen to the local time at which it started.
internal fun activitySlot(hour: Int) = when (hour) {
    in 6..11 -> 0
    in 12..16 -> 1
    in 17..20 -> 2
    else -> 3
}

internal fun insights(rows: List<Listen>, today: LocalDate, days: Int): Insights {
    val first = if (days == 0) LocalDate.MIN else today.minusDays(days - 1L)
    val plays = rows.filter { it.ms > 0 && it.at.toLocalDate() in first..today }
    val dates = plays.mapTo(hashSetOf()) { it.at.toLocalDate() }
    var day = if (today in dates) today else today.minusDays(1)
    var streak = 0
    while (day in dates) {
        streak++
        day = day.minusDays(1)
    }
    val groups = plays.groupBy { activitySlot(it.at.hour) * 7 + it.at.dayOfWeek.value - 1 }
    val cells = List(28) { index ->
        val group = groups[index].orEmpty()
        val top = group.groupBy { it.id }.values.maxByOrNull { tracks -> tracks.sumOf { it.ms } }
        ActivityCell(group.sumOf { it.ms }, top?.first()?.title)
    }
    val peak = if (plays.isEmpty()) null else (0..3).maxByOrNull { slot ->
        cells.subList(slot * 7, slot * 7 + 7).sumOf { it.ms }
    }
    fun rank(groups: Map<String, List<Listen>>, label: (String, Listen) -> String, showFolder: Boolean = false) =
        groups.map { (key, group) ->
            Rotation(label(key, group.first()), group.size, group.sumOf { it.ms },
                if (showFolder) group.first().folder else null)
        }.sortedWith(compareByDescending<Rotation> { it.ms }.thenByDescending { it.plays }.thenBy { it.name }).take(3)
    val songs = rank(plays.groupBy { it.id }, { _, row -> row.title }, true)
    val folders = rank(plays.filter { it.folderId != null }.groupBy { it.folderId!! },
        { id, row -> row.folder ?: id })
    val artists = rank(plays.flatMap { row -> row.artists.distinct().map { it to row } }
        .groupBy({ it.first }, { it.second }), { name, _ -> name })
    val paired = plays.filter { it.backdrop != null }
    val backdrop = rank(paired.groupBy { it.backdrop!! }, { name, _ -> name }).firstOrNull()
    return Insights(plays.sumOf { it.ms }, plays.size, plays.distinctBy { it.id }.size, streak,
        peak, cells, listOf(songs, folders, artists), backdrop, paired.sumOf { it.ms })
}
