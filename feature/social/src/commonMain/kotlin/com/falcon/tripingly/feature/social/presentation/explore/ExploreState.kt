package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.runtime.Immutable
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.config.ConfigItem
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.core.ui.UiText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/** Where Explore looks: everywhere, around me, or in a picked city, region or country. */
sealed interface Where {
    data object Worldwide : Where
    data object NearMe : Where
    data class Place(val place: PlaceSearchResult) : Where
}

/** The chips of the filter row. */
enum class ExploreChip { Where, Kind, Time }

/** What Near me is missing: the permission (asked, or only in Settings), or the phone's location being on. */
enum class LocationNeed { Allow, OpenSettings, TurnOn }

/** The filter row: what each chip has picked, and the chip whose change is loading. */
@Immutable
data class FiltersState(
    val where: Where = Where.Worldwide,
    val kind: ExploreKind = ExploreKind.All,
    /** The periods to pick from under Trips: the server's list, in its order. */
    val periods: ImmutableList<ConfigItem> = persistentListOf(),
    /** The picked period's key; the server's default one at start. */
    val period: String? = null,
    /** A small loader on this chip's icon until the list's answer. */
    val loadingChip: ExploreChip? = null,
) {
    /** Where shows only under Trips and Spots: All is always worldwide (Shahin, 2026-12-07). It slides in and out. */
    val isWhereShown: Boolean get() = kind != ExploreKind.All

    /** Time shows only under Trips, where it applies (Shahin, 2026-12-03: it slides in and out). */
    val isTimeShown: Boolean get() = kind == ExploreKind.Trips

    val pickedPeriod: ConfigItem? get() = periods.firstOrNull { it.key == period }

    /** The server's default period, or its first. */
    internal fun withDefaultPeriod() = copy(period = (periods.firstOrNull { it.isDefault } ?: periods.firstOrNull())?.key)

    /** The server's [periods], keeping the picked one while it's still offered, else its default one. */
    internal fun withPeriods(periods: List<ConfigItem>) = copy(
        periods = periods.toImmutableList(),
        period = period?.takeIf { key -> periods.any { it.key == key } } ?: (periods.firstOrNull { it.isDefault } ?: periods.firstOrNull())?.key,
    )
}

/** The list: the trips and spots the filters found, and how far loading them got. */
@Immutable
data class FeedState(
    val items: ImmutableList<ExploreItem> = persistentListOf(),
    /** The first page came (or failed); until then the skeleton shows. */
    val hasLoaded: Boolean = false,
    /** Why the first page couldn't load when there's nothing to show: the error screen. */
    val loadError: UiText? = null,
    /** The user pulled to refresh: its spinner shows until the answer. Only a pull shows it. */
    val isRefreshing: Boolean = false,
) {
    /**
     * The rows the list draws ([arrange]), built with the state, not while drawing. A copy that keeps the same items (the
     * pull's spinner) keeps their rows too.
     */
    internal val blocks: List<FeedBlock> = LastArranged.of(items)
}

/** The rows of the last items arranged: every copy of a feed state with the same items list gets them without arranging again. */
private object LastArranged {
    private var last: Pair<List<ExploreItem>, List<FeedBlock>>? = null

    fun of(items: List<ExploreItem>): List<FeedBlock> {
        last?.let { (arranged, blocks) -> if (arranged === items) return blocks }
        return arrange(items).also { last = items to it }
    }
}

/** The people a search found, in the rows and the sheet, with how many there are in all (up to 999, "999+"). */
@Immutable
data class PeopleState(
    val people: ImmutableList<Person> = persistentListOf(),
    val total: Int = 0,
    val hasLoaded: Boolean = false,
    /** The people whose Follow or Unfollow tap waits for the server: their button spins. */
    val pendingFollows: PersistentSet<String> = persistentSetOf(),
)

/** The search field's text and the people it found. */
@Immutable
data class SearchState(
    val query: String = "",
    val people: PeopleState = PeopleState(),
    /** From the first key until the list's answer: the field's icon spins. */
    val isLoading: Boolean = false,
) {
    /** Long enough to search people: their rows show above the list. */
    val isSearching: Boolean get() = query.trim().removePrefix("@").length >= UserRepository.MIN_SEARCH_LENGTH
}
