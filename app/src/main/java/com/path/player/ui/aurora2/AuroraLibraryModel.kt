package com.path.player.ui.aurora2

import com.path.player.designsystem.OsDensity
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsNumbers
import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.DuplicateDetector
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaKind
import com.path.player.ui.LibraryFilter
import com.path.player.ui.LibrarySort
import com.path.player.ui.SortDirection

internal enum class AuroraLibraryLayout { GRID, LIST }

internal data class AuroraLibraryChip(
    val filter: LibraryFilter,
    val label: String,
    val count: Int
)

internal data class AuroraLibraryKindCounts(val movies: Int, val episodes: Int)

/**
 * What the empty-state button actually does. The screen routes on this value, never on the
 * Persian label, so changing the copy can never silently change the action.
 */
internal enum class AuroraLibraryEmptyAction { NONE, SCAN_DEVICE, CHOOSE_FOLDER }

/**
 * Everything the Library chrome needs to render. The screen supplies real counts; the
 * model decides copy, chip counts, result summary and empty states. No Compose types leak
 * in, so this is unit-tested on the JVM.
 */
internal data class AuroraLibraryPresentation(
    val layout: AuroraLibraryLayout,
    val columns: Int,
    val chips: List<AuroraLibraryChip>,
    val sortLabel: String,
    val directionLabel: String,
    val resultSummary: String,
    val selectionSummary: String?,
    val showSearch: Boolean,
    val emptyTitle: String,
    val emptyMessage: String,
    val emptyAction: String?,
    val emptyActionKind: AuroraLibraryEmptyAction,
    val kindCounts: AuroraLibraryKindCounts,
    /** The library itself is empty; the "no results for this filter" card must not also show. */
    val emptyStateVisible: Boolean,
    /** A non-empty library has no row for the current query/filter. */
    val noResultsVisible: Boolean,
    /** A bulk selection can be started only while there is something to select. */
    val selectionToggleVisible: Boolean,
    /** The bulk bar renders only for an active selection over a non-empty library. */
    val selectionBarVisible: Boolean
)

internal object AuroraLibraryModel {

    fun columns(availableWidthDp: Int, density: OsDensity, layout: AuroraLibraryLayout): Int =
        if (layout == AuroraLibraryLayout.LIST) 1
        else OsLayoutMetrics.gridColumns(availableWidthDp, density)

    fun kindCounts(entries: List<ClassifiedLibraryVideo>): AuroraLibraryKindCounts =
        AuroraLibraryKindCounts(
            movies = entries.count { it.parsed.kind == MediaKind.MOVIE },
            episodes = entries.count { it.parsed.kind == MediaKind.SERIES_EPISODE }
        )

    fun chips(
        entries: List<ClassifiedLibraryVideo>,
        favorites: Set<String>,
        duplicateUris: Set<String>
    ): List<AuroraLibraryChip> = LibraryFilter.entries.map { filter ->
        val count = when (filter) {
            LibraryFilter.ALL -> entries.size
            LibraryFilter.MOVIES -> entries.count { it.parsed.kind == MediaKind.MOVIE }
            LibraryFilter.SERIES -> entries.count { it.parsed.kind == MediaKind.SERIES_EPISODE }
            LibraryFilter.FAVORITES -> entries.count { it.video.uri in favorites }
            LibraryFilter.DUPLICATES -> entries.count { it.video.uri in duplicateUris }
        }
        AuroraLibraryChip(filter = filter, label = filter.label, count = count)
    }

    fun presentation(
        totalCount: Int,
        resultCount: Int,
        entries: List<ClassifiedLibraryVideo>,
        query: String,
        sort: LibrarySort,
        direction: SortDirection,
        layout: AuroraLibraryLayout,
        columns: Int,
        favorites: Set<String>,
        duplicateUris: Set<String>,
        selectedCount: Int,
        isScanning: Boolean,
        isIndexLoading: Boolean,
        selectionMode: Boolean,
        deviceAccessGranted: Boolean,
        hasFolderSelected: Boolean
    ): AuroraLibraryPresentation {
        val hasQuery = query.isNotBlank()
        val summary = when {
            totalCount == 0 -> "کتابخانه خالی است"
            hasQuery -> "${OsNumbers.count(resultCount)} نتیجه برای «$query»"
            resultCount == totalCount -> "${OsNumbers.count(totalCount)} ویدیو"
            else -> "${OsNumbers.count(resultCount)} از ${OsNumbers.count(totalCount)} ویدیو"
        }
        val empty = when {
            !deviceAccessGranted -> EmptyCopy(
                title = "دسترسی به رسانه داده نشده",
                message = "OS فقط به ویدیوهایی دسترسی دارد که خودت انتخاب می‌کنی. اجازهٔ رسانه بده یا یک پوشه انتخاب کن.",
                action = "اجازه و اسکن دستگاه",
                actionKind = AuroraLibraryEmptyAction.SCAN_DEVICE
            )
            hasFolderSelected && totalCount == 0 -> EmptyCopy(
                title = "پوشهٔ انتخابی ویدیویی ندارد",
                message = "پوشهٔ دیگری انتخاب کن یا اسکن دستگاه را اجرا کن. فایل‌های پشتیبانی‌شده در پوشه پیدا نشدند.",
                action = "انتخاب پوشهٔ دیگر",
                actionKind = AuroraLibraryEmptyAction.CHOOSE_FOLDER
            )
            isScanning -> EmptyCopy(
                title = "در حال آماده‌سازی کتابخانه",
                message = "ویدیوهای در دسترس جمع‌آوری می‌شوند. این فهرست به‌زودی پر می‌شود.",
                action = null,
                actionKind = AuroraLibraryEmptyAction.NONE
            )
            else -> EmptyCopy(
                title = "کتابخانه خالی است",
                message = "برای پیدا کردن ویدیوهای گوشی، اسکن رسانه را اجرا کن یا یک پوشه انتخاب کن.",
                action = "اسکن ویدیوهای دستگاه",
                actionKind = AuroraLibraryEmptyAction.SCAN_DEVICE
            )
        }
        return AuroraLibraryPresentation(
            layout = layout,
            columns = columns,
            chips = chips(entries, favorites, duplicateUris),
            sortLabel = sort.label,
            directionLabel = direction.label,
            resultSummary = summary,
            selectionSummary = if (selectedCount > 0) {
                "${OsNumbers.count(selectedCount)} ویدیو انتخاب شده"
            } else null,
            showSearch = totalCount > 0,
            emptyTitle = empty.title,
            emptyMessage = empty.message,
            emptyAction = empty.action,
            emptyActionKind = empty.actionKind,
            kindCounts = kindCounts(entries),
            emptyStateVisible = totalCount == 0 && !isIndexLoading,
            noResultsVisible = totalCount > 0 && resultCount == 0,
            selectionToggleVisible = totalCount > 0,
            selectionBarVisible = selectionMode && totalCount > 0
        )
    }

    /**
     * Duplicate candidates for the whole library. Deliberately has no filter parameter: the
     * chip count and the duplicate panel describe every video, not only the current filter.
     */
    fun duplicateUris(videos: List<LibraryVideo>): Set<String> = DuplicateDetector.duplicateUris(videos)

    fun noResultsCopy(query: String): String =
        if (query.isBlank()) {
            "فیلتر فعلی نتیجه‌ای ندارد. فیلتر را عوض کن یا همه را انتخاب کن."
        } else {
            "برای «$query» چیزی پیدا نشد. املا یا فیلتر را بررسی کن."
        }

    private data class EmptyCopy(
        val title: String,
        val message: String,
        val action: String?,
        val actionKind: AuroraLibraryEmptyAction
    )
}
