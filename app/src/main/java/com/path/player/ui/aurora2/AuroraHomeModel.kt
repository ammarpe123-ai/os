package com.path.player.ui.aurora2

import com.path.player.designsystem.OsNumbers
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaKind
import com.path.player.library.MediaTitleParser

/** Which real state the Home hero should surface. */
internal enum class AuroraHeroMode { NOW_PLAYING, RESUME, EMPTY }

internal data class AuroraHero(
    val mode: AuroraHeroMode,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val progress: Float,
    val primaryLabel: String
)

/** A measured Home statistic. Values are already Persian-formatted. */
internal enum class AuroraHomeStatKind { VIDEOS, MOVIES, EPISODES, FOLDERS, FAVORITES, PLAYLISTS }

internal data class AuroraHomeStat(
    val kind: AuroraHomeStatKind,
    val value: String,
    val label: String
)

/** Sections are ordered and only present when they have real content. */
internal enum class AuroraHomeSectionId { CONTINUE, COLLECTIONS, RECENT, FOLDERS, FAVORITES, PLAYLISTS }

internal data class AuroraHomeSection(
    val id: AuroraHomeSectionId,
    val title: String,
    val eyebrow: String,
    val actionLabel: String?,
    val count: Int
)

/** A derived, explainable collection. It never invents media. */
internal data class AuroraCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val videoUris: List<String>
)

internal data class AuroraHomePlan(
    val hero: AuroraHero,
    val stats: List<AuroraHomeStat>,
    val sections: List<AuroraHomeSection>,
    val showEmptyLibrary: Boolean,
    val isBusy: Boolean
)

internal data class AuroraHomeSnapshot(
    val videoCount: Int,
    val folderCount: Int,
    val favoriteCount: Int,
    val playlistCount: Int,
    val historyCount: Int,
    val isScanning: Boolean,
    val hasActiveMedia: Boolean,
    val activeTitle: String = "",
    val activeSubtitle: String = "",
    val activeProgress: Float = 0f,
    val resumeTitle: String = "",
    val resumeSubtitle: String = "",
    val resumeProgress: Float = 0f,
    val resumeIsComplete: Boolean = false
)

/**
 * Pure Home composition. The screen renders exactly what this plan reports, so a missing
 * capability never appears as a decorative empty card and every count is real.
 */
internal object AuroraHomeModel {

    fun plan(snapshot: AuroraHomeSnapshot): AuroraHomePlan {
        val stats = listOf(
            AuroraHomeStat(AuroraHomeStatKind.VIDEOS, OsNumbers.count(snapshot.videoCount), "ویدیو"),
            AuroraHomeStat(AuroraHomeStatKind.FOLDERS, OsNumbers.count(snapshot.folderCount), "پوشه"),
            AuroraHomeStat(AuroraHomeStatKind.FAVORITES, OsNumbers.count(snapshot.favoriteCount), "علاقه‌مندی"),
            AuroraHomeStat(AuroraHomeStatKind.PLAYLISTS, OsNumbers.count(snapshot.playlistCount), "فهرست")
        )
        val sections = buildList {
            if (snapshot.historyCount > 0) {
                add(
                    AuroraHomeSection(
                        id = AuroraHomeSectionId.CONTINUE,
                        title = "ادامهٔ تماشا",
                        eyebrow = "ادامه",
                        actionLabel = "تاریخچه",
                        count = snapshot.historyCount
                    )
                )
            }
            if (snapshot.videoCount > 0) {
                add(
                    AuroraHomeSection(
                        id = AuroraHomeSectionId.RECENT,
                        title = "به‌تازگی اضافه شده",
                        eyebrow = "تازه",
                        actionLabel = "همه",
                        count = snapshot.videoCount
                    )
                )
            }
            if (snapshot.folderCount > 0) {
                add(
                    AuroraHomeSection(
                        id = AuroraHomeSectionId.FOLDERS,
                        title = "پوشه‌ها",
                        eyebrow = "ساختار",
                        actionLabel = "مدیریت",
                        count = snapshot.folderCount
                    )
                )
            }
            if (snapshot.favoriteCount > 0) {
                add(
                    AuroraHomeSection(
                        id = AuroraHomeSectionId.FAVORITES,
                        title = "علاقه‌مندی‌ها",
                        eyebrow = "نشان‌شده",
                        actionLabel = "همه",
                        count = snapshot.favoriteCount
                    )
                )
            }
            if (snapshot.playlistCount > 0) {
                add(
                    AuroraHomeSection(
                        id = AuroraHomeSectionId.PLAYLISTS,
                        title = "فهرست‌های پخش",
                        eyebrow = "فهرست‌ها",
                        actionLabel = "مدیریت",
                        count = snapshot.playlistCount
                    )
                )
            }
        }
        return AuroraHomePlan(
            hero = hero(snapshot),
            stats = stats,
            sections = sections,
            showEmptyLibrary = snapshot.videoCount == 0 && !snapshot.isScanning,
            isBusy = snapshot.isScanning
        )
    }

    fun hero(snapshot: AuroraHomeSnapshot): AuroraHero = when {
        snapshot.hasActiveMedia -> AuroraHero(
            mode = AuroraHeroMode.NOW_PLAYING,
            eyebrow = "در حال پخش",
            title = snapshot.activeTitle,
            subtitle = snapshot.activeSubtitle,
            progress = snapshot.activeProgress.coerceIn(0f, 1f),
            primaryLabel = "بازکردن پخش‌کننده"
        )
        snapshot.historyCount > 0 -> AuroraHero(
            mode = AuroraHeroMode.RESUME,
            eyebrow = "ادامهٔ تماشا",
            title = snapshot.resumeTitle,
            subtitle = snapshot.resumeSubtitle,
            progress = snapshot.resumeProgress.coerceIn(0f, 1f),
            primaryLabel = if (snapshot.resumeIsComplete) "تماشای دوباره" else "ادامه"
        )
        else -> AuroraHero(
            mode = AuroraHeroMode.EMPTY,
            eyebrow = "شروع",
            title = "صفحهٔ تو، داستان تو",
            subtitle = "یک ویدیو انتخاب کن یا کتابخانه را اسکن کن",
            progress = 0f,
            primaryLabel = "انتخاب ویدیو"
        )
    }

    /**
     * Real, explainable collections. Order is stable and the list is capped so Home stays a
     * dashboard instead of an endless shelf.
     */
    fun collections(
        videos: List<LibraryVideo>,
        historyUris: Set<String>,
        favoriteUris: Set<String>,
        nowMillis: Long,
        limit: Int = 3,
        resumeUris: Set<String> = historyUris
    ): List<AuroraCollection> {
        if (videos.isEmpty() || limit <= 0) return emptyList()
        val resume = videos.filter { it.uri in resumeUris && it.uri !in favoriteUris }
        val unseen = videos.filter { it.uri !in historyUris }
        val recent = videos.filter { video ->
            nowMillis > 0L && video.lastModified > 0L &&
                nowMillis - video.lastModified in 0..FOURTEEN_DAYS_MS
        }
        val series = videos
            .map { it to MediaTitleParser.parse(it.displayName) }
            .filter { it.second.kind == MediaKind.SERIES_EPISODE }
            .groupBy { it.second.title.lowercase(java.util.Locale.ROOT) }
            .filterValues { it.size >= 2 }
            .values
            .map { group -> group.map { it.first } }

        val candidates = buildList {
            if (resume.isNotEmpty()) {
                add(
                    AuroraCollection(
                        id = "resume",
                        title = "نیمه‌کاره‌ها",
                        subtitle = "${OsNumbers.count(resume.size)} ویدیو در تاریخچه",
                        videoUris = resume.take(MAX_COLLECTION_ITEMS).map { it.uri }
                    )
                )
            }
            if (recent.isNotEmpty()) {
                add(
                    AuroraCollection(
                        id = "recent",
                        title = "تازه‌ها",
                        subtitle = "${OsNumbers.count(recent.size)} ویدیو در دو هفتهٔ گذشته",
                        videoUris = recent.sortedByDescending { it.lastModified }
                            .take(MAX_COLLECTION_ITEMS).map { it.uri }
                    )
                )
            }
            series.firstOrNull()?.let { episodes ->
                add(
                    AuroraCollection(
                        id = "series",
                        title = "سریال‌ها",
                        subtitle = "${OsNumbers.count(episodes.size)} قسمت از یک سریال",
                        videoUris = episodes.take(MAX_COLLECTION_ITEMS).map { it.uri }
                    )
                )
            }
            if (unseen.isNotEmpty() && unseen.size < videos.size) {
                add(
                    AuroraCollection(
                        id = "unseen",
                        title = "دیده‌نشده‌ها",
                        subtitle = "${OsNumbers.count(unseen.size)} ویدیو هنوز باز نشده",
                        videoUris = unseen.take(MAX_COLLECTION_ITEMS).map { it.uri }
                    )
                )
            }
        }
        val known = videos.map { it.uri }.toSet()
        return candidates
            .filter { collection -> collection.videoUris.all { it in known } }
            .distinctBy { it.id }
            .take(limit)
    }

    private const val FOURTEEN_DAYS_MS = 14L * 24L * 60L * 60L * 1000L
    private const val MAX_COLLECTION_ITEMS = 20
}
