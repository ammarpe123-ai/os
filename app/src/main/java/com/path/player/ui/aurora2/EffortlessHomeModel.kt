package com.path.player.ui.aurora2

/** One real, tappable Home action. Nothing here is decorative. */
internal enum class EffortlessActionId { OPEN_VIDEO, OPEN_PLAYER, RESUME, CHOOSE_FOLDER, SCAN_DEVICE, LIBRARY, TOOLS }

internal data class EffortlessAction(
    val id: EffortlessActionId,
    val label: String,
    val hint: String
)

internal enum class EffortlessSectionId { CONTINUE, RECENT }

internal data class EffortlessSection(
    val id: EffortlessSectionId,
    val title: String,
    val eyebrow: String,
    val actionLabel: String?,
    val count: Int
)

internal data class EffortlessHomePlan(
    val hero: AuroraHero,
    val primary: EffortlessAction,
    val secondary: List<EffortlessAction>,
    val emptyActions: List<EffortlessAction>,
    val sections: List<EffortlessSection>,
    val showOnboarding: Boolean,
    val showEmptyLibrary: Boolean,
    val isBusy: Boolean
)

internal data class EffortlessHomeSnapshot(
    val videoCount: Int,
    val historyCount: Int,
    val isScanning: Boolean,
    val hasActiveMedia: Boolean,
    val activeTitle: String = "",
    val activeSubtitle: String = "",
    val activeProgress: Float = 0f,
    val resumeTitle: String = "",
    val resumeSubtitle: String = "",
    val resumeProgress: Float = 0f,
    val resumeIsComplete: Boolean = false,
    val toolsVisible: Boolean = true,
    val onboardingCompleted: Boolean = true
)

/**
 * Home as a player home, not a dashboard: one hero, one primary action, one quiet secondary
 * row, and only the shelves that carry real content. Hero rules stay in [AuroraHomeModel] so
 * there is a single source of truth for now-playing/resume/empty.
 */
internal object EffortlessHomeModel {

    private val openVideo = EffortlessAction(
        id = EffortlessActionId.OPEN_VIDEO,
        label = "باز کردن ویدیو",
        hint = "فایل ویدیویی از گوشی انتخاب کن"
    )

    fun plan(snapshot: EffortlessHomeSnapshot): EffortlessHomePlan {
        val hero = AuroraHomeModel.hero(
            AuroraHomeSnapshot(
                videoCount = snapshot.videoCount,
                folderCount = 0,
                favoriteCount = 0,
                playlistCount = 0,
                historyCount = snapshot.historyCount,
                isScanning = snapshot.isScanning,
                hasActiveMedia = snapshot.hasActiveMedia,
                activeTitle = snapshot.activeTitle,
                activeSubtitle = snapshot.activeSubtitle,
                activeProgress = snapshot.activeProgress,
                resumeTitle = snapshot.resumeTitle,
                resumeSubtitle = snapshot.resumeSubtitle,
                resumeProgress = snapshot.resumeProgress,
                resumeIsComplete = snapshot.resumeIsComplete
            )
        )
        val primary = when (hero.mode) {
            AuroraHeroMode.NOW_PLAYING -> EffortlessAction(
                id = EffortlessActionId.OPEN_PLAYER,
                label = "بازگشت به پخش",
                hint = snapshot.activeTitle
            )
            AuroraHeroMode.RESUME -> EffortlessAction(
                id = EffortlessActionId.RESUME,
                label = hero.primaryLabel,
                hint = snapshot.resumeTitle
            )
            AuroraHeroMode.EMPTY -> openVideo
        }
        val secondary = buildList {
            if (hero.mode != AuroraHeroMode.EMPTY) add(openVideo)
            add(
                EffortlessAction(
                    id = EffortlessActionId.LIBRARY,
                    label = "کتابخانه",
                    hint = if (snapshot.videoCount > 0) {
                        "همهٔ ویدیوها و پوشه‌ها"
                    } else {
                        "هنوز خالی است"
                    }
                )
            )
            if (snapshot.toolsVisible) {
                add(
                    EffortlessAction(
                        id = EffortlessActionId.TOOLS,
                        label = "ابزارها",
                        hint = "مدل‌ها، زیرنویس و پشتیبان"
                    )
                )
            }
        }
        val sections = buildList {
            if (snapshot.historyCount > 0) {
                add(
                    EffortlessSection(
                        id = EffortlessSectionId.CONTINUE,
                        title = "ادامهٔ تماشا",
                        eyebrow = "ادامه",
                        actionLabel = "تاریخچه",
                        count = snapshot.historyCount
                    )
                )
            }
            if (snapshot.videoCount > 0) {
                add(
                    EffortlessSection(
                        id = EffortlessSectionId.RECENT,
                        title = "به‌تازگی اضافه شده",
                        eyebrow = "تازه",
                        actionLabel = "کتابخانه",
                        count = snapshot.videoCount
                    )
                )
            }
        }
        return EffortlessHomePlan(
            hero = hero,
            primary = primary,
            secondary = secondary,
            emptyActions = if (snapshot.videoCount == 0 && !snapshot.isScanning) {
                listOf(
                    EffortlessAction(
                        id = EffortlessActionId.CHOOSE_FOLDER,
                        label = "انتخاب پوشه",
                        hint = "فقط همان پوشه‌ای که خودت اجازه بدهی"
                    ),
                    EffortlessAction(
                        id = EffortlessActionId.SCAN_DEVICE,
                        label = "اسکن دستگاه",
                        hint = "ویدیوهای قابل‌دسترسی گوشی"
                    )
                )
            } else {
                emptyList()
            },
            sections = sections,
            showOnboarding = !snapshot.onboardingCompleted,
            showEmptyLibrary = snapshot.videoCount == 0 && !snapshot.isScanning,
            isBusy = snapshot.isScanning
        )
    }

    /** The hero item must not appear again in the continue shelf. */
    fun continueRow(
        historyUris: List<String>,
        heroUri: String?,
        limit: Int = 6
    ): List<String> {
        if (limit <= 0) return emptyList()
        return historyUris
            .filter { heroUri == null || !it.equals(heroUri, ignoreCase = false) }
            .distinct()
            .take(limit)
    }
}
