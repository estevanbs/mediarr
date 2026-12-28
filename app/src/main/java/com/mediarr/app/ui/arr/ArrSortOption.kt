package com.mediarr.app.ui.arr

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mediarr.app.R
import com.mediarr.app.core.model.BazarrWantedEpisode
import com.mediarr.app.core.model.BazarrWantedMovie
import com.mediarr.app.core.model.LingarrMovie
import com.mediarr.app.core.model.LingarrShow
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.ProwlarrSearchResult
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary

enum class ArrSortOption(
    @StringRes val labelRes: Int,
) {
    TITLE_ASC(R.string.arr_sort_title_asc),
    TITLE_DESC(R.string.arr_sort_title_desc),
    YEAR_DESC(R.string.arr_sort_year_desc),
    YEAR_ASC(R.string.arr_sort_year_asc),
    SIZE_DESC(R.string.arr_sort_size_desc),
    SIZE_ASC(R.string.arr_sort_size_asc),
    MISSING_FIRST(R.string.arr_sort_missing_first),
    RECENT_ADDED(R.string.arr_sort_recent_added),
    PRIORITY(R.string.arr_sort_priority),
    SEEDERS(R.string.arr_sort_seeders),
}

val SONARR_SORT_OPTIONS = listOf(
    ArrSortOption.TITLE_ASC,
    ArrSortOption.TITLE_DESC,
    ArrSortOption.YEAR_DESC,
    ArrSortOption.YEAR_ASC,
    ArrSortOption.SIZE_DESC,
    ArrSortOption.SIZE_ASC,
    ArrSortOption.MISSING_FIRST,
    ArrSortOption.RECENT_ADDED,
)

val RADARR_SORT_OPTIONS = listOf(
    ArrSortOption.TITLE_ASC,
    ArrSortOption.TITLE_DESC,
    ArrSortOption.YEAR_DESC,
    ArrSortOption.YEAR_ASC,
    ArrSortOption.SIZE_DESC,
    ArrSortOption.SIZE_ASC,
    ArrSortOption.MISSING_FIRST,
    ArrSortOption.RECENT_ADDED,
)

val BAZARR_SORT_OPTIONS = listOf(
    ArrSortOption.TITLE_ASC,
    ArrSortOption.TITLE_DESC,
    ArrSortOption.RECENT_ADDED,
)

val PROWLARR_INDEXER_SORT_OPTIONS = listOf(
    ArrSortOption.PRIORITY,
    ArrSortOption.TITLE_ASC,
    ArrSortOption.TITLE_DESC,
)

val PROWLARR_SEARCH_SORT_OPTIONS = listOf(
    ArrSortOption.SEEDERS,
    ArrSortOption.SIZE_DESC,
    ArrSortOption.SIZE_ASC,
    ArrSortOption.TITLE_ASC,
)

val LINGARR_SORT_OPTIONS = listOf(
    ArrSortOption.TITLE_ASC,
    ArrSortOption.TITLE_DESC,
    ArrSortOption.RECENT_ADDED,
)

fun sortSonarrSeries(
    items: List<SonarrSeries>,
    sort: ArrSortOption,
): List<SonarrSeries> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    ArrSortOption.YEAR_DESC -> items.sortedWith(compareByDescending<SonarrSeries> { it.year }.thenBy { it.title.lowercase() })
    ArrSortOption.YEAR_ASC -> items.sortedWith(compareBy<SonarrSeries> { if (it.year > 0) it.year else Int.MAX_VALUE }.thenBy { it.title.lowercase() })
    ArrSortOption.SIZE_DESC -> items.sortedWith(
        compareByDescending<SonarrSeries> { it.statistics?.sizeOnDisk ?: 0L }.thenBy { it.title.lowercase() },
    )
    ArrSortOption.SIZE_ASC -> items.sortedWith(
        compareBy<SonarrSeries> { it.statistics?.sizeOnDisk ?: 0L }.thenBy { it.title.lowercase() },
    )
    ArrSortOption.MISSING_FIRST -> items.sortedWith(
        compareBy<SonarrSeries> { s ->
            val st = s.statistics
            if (st != null && st.episodeCount > 0) st.episodeFileCount.toDouble() / st.episodeCount.toDouble() else 1.0
        }.thenBy { it.title.lowercase() },
    )
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.id }
    else -> items.sortedBy { it.title.lowercase() }
}

fun sortRadarrMovies(
    items: List<RadarrMovie>,
    sort: ArrSortOption,
): List<RadarrMovie> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    ArrSortOption.YEAR_DESC -> items.sortedWith(compareByDescending<RadarrMovie> { it.year }.thenBy { it.title.lowercase() })
    ArrSortOption.YEAR_ASC -> items.sortedWith(compareBy<RadarrMovie> { if (it.year > 0) it.year else Int.MAX_VALUE }.thenBy { it.title.lowercase() })
    ArrSortOption.SIZE_DESC -> items.sortedWith(compareByDescending<RadarrMovie> { it.sizeOnDisk }.thenBy { it.title.lowercase() })
    ArrSortOption.SIZE_ASC -> items.sortedWith(compareBy<RadarrMovie> { it.sizeOnDisk }.thenBy { it.title.lowercase() })
    ArrSortOption.MISSING_FIRST -> items.sortedWith(compareBy<RadarrMovie> { it.hasFile }.thenBy { it.title.lowercase() })
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.id }
    else -> items.sortedBy { it.title.lowercase() }
}

fun sortBazarrMovies(
    items: List<BazarrWantedMovie>,
    sort: ArrSortOption,
): List<BazarrWantedMovie> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.radarrId }
    else -> items.sortedBy { it.title.lowercase() }
}

fun sortBazarrEpisodes(
    items: List<BazarrWantedEpisode>,
    sort: ArrSortOption,
): List<BazarrWantedEpisode> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedWith(
        compareBy<BazarrWantedEpisode> { it.seriesTitle.lowercase() }.thenBy { it.episodeNumber },
    )
    ArrSortOption.TITLE_DESC -> items.sortedWith(
        compareByDescending<BazarrWantedEpisode> { it.seriesTitle.lowercase() }.thenBy { it.episodeNumber },
    )
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.sonarrEpisodeId }
    else -> items.sortedBy { it.seriesTitle.lowercase() }
}

fun sortProwlarrIndexers(
    items: List<ProwlarrIndexer>,
    sort: ArrSortOption,
): List<ProwlarrIndexer> = when (sort) {
    ArrSortOption.PRIORITY -> items.sortedWith(
        compareByDescending<ProwlarrIndexer> { it.enable }.thenBy { it.priority }.thenBy { it.name.lowercase() },
    )
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.name.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.name.lowercase() }
    else -> items.sortedBy { it.name.lowercase() }
}

fun sortProwlarrResults(
    items: List<ProwlarrSearchResult>,
    sort: ArrSortOption,
): List<ProwlarrSearchResult> = when (sort) {
    ArrSortOption.SEEDERS -> items.sortedWith(
        compareByDescending<ProwlarrSearchResult> { it.seeders ?: -1 }.thenByDescending { it.size },
    )
    ArrSortOption.SIZE_DESC -> items.sortedByDescending { it.size }
    ArrSortOption.SIZE_ASC -> items.sortedBy { it.size }
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    else -> items.sortedByDescending { it.seeders ?: -1 }
}

fun sortLingarrMovies(
    items: List<LingarrMovie>,
    sort: ArrSortOption,
): List<LingarrMovie> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.id }
    else -> items.sortedBy { it.title.lowercase() }
}

fun sortLingarrShows(
    items: List<LingarrShow>,
    sort: ArrSortOption,
): List<LingarrShow> = when (sort) {
    ArrSortOption.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
    ArrSortOption.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    ArrSortOption.RECENT_ADDED -> items.sortedByDescending { it.id }
    else -> items.sortedBy { it.title.lowercase() }
}

@Composable
internal fun ArrOrderByButton(
    selected: ArrSortOption,
    options: List<ArrSortOption>,
    onSelect: (ArrSortOption) -> Unit,
    accentColor: Color = PrimaryViolet,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = stringResource(selected.labelRes)
    Box(modifier = modifier) {
        TonalFilterPill(
            label = stringResource(R.string.arr_order_by_value, selectedLabel),
            selected = selected != options.firstOrNull(),
            leadingIcon = Icons.AutoMirrored.Rounded.Sort,
            accentColor = accentColor,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(SurfaceElevated),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(option.labelRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) accentColor else TextPrimary,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
