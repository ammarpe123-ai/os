package com.path.player.ui.studio

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.automirrored.outlined.Segment
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsSpacing
import com.path.player.ui.components.OsInlineState
import com.path.player.ui.components.OsInlineTone
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.osAccentBrush
import com.path.player.core.model.MediaIdentity
import com.path.player.library.LibraryVideo
import com.path.player.os4.OsExperienceMode
import com.path.player.security.lock.AppLockSettings
import com.path.player.os4.OsExperiencePolicy
import com.path.player.security.vault.VaultItem
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalMediaMetadata
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.SmartCollection
import com.path.player.studio.StudioStore
import com.path.player.studio.VideoTranscript
import com.path.player.studio.WatchEvent
import com.path.player.ui.LibraryUiState
import com.path.player.ui.PlayerUiState
import com.path.player.ui.components.Aurora3Menu
import com.path.player.ui.components.Aurora3MenuItem
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class StudioPage {
    HOME,
    AI,
    SUBTITLES,
    QUEUE,
    SEARCH,
    CHAPTERS,
    METADATA,
    COLLECTIONS,
    STORAGE,
    ANALYTICS,
    BACKUP,
    HEALTH,
    VAULT,
    LEARNING,
    QUALITY,
    EXPORT,
    ADVANCED,
    CAPABILITIES,
    CAST_INFO
}

/**
 * One consistent read of the Studio stores. Loaded off the main thread; every page receives these
 * values instead of touching disk while it composes.
 */
private data class StudioData(
    val metadata: Map<String, LocalMediaMetadata>,
    val transcripts: Map<String, VideoTranscript>,
    val watchEvents: List<WatchEvent>,
    val models: List<InstalledLocalModel>,
    val userCollections: List<SmartCollection>,
    val settings: Map<String, String>
)

internal data class StudioActions(
    val onPlay: (LibraryVideo) -> Unit,
    val onJumpTo: (LibraryVideo, Long) -> Unit,
    val onPlayVault: (VaultItem) -> Unit,
    /** Binds a saved subtitle to the exact media identity it was authored for. */
    val onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    val onLibraryRestored: () -> Unit
)

@Composable
internal fun StudioScreen(
    state: LibraryUiState,
    playerUi: PlayerUiState,
    actions: StudioActions,
    modifier: Modifier = Modifier,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT,
    appLock: AppLockSettings = AppLockSettings.DEFAULT,
    onRemoteCommand: (com.path.player.sync.RemoteCommand) -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember { StudioStore(context) }
    val modelStore = remember { LocalModelPackageStore(context) }
    var page by rememberSaveable { mutableStateOf(StudioPage.HOME) }
    var dataVersion by remember { mutableIntStateOf(0) }
    var selectedUri by rememberSaveable {
        mutableStateOf(playerUi.mediaUri?.toString().orEmpty())
    }
    // Every Studio read touches disk: the transcript store alone can hold thousands of JSON files
    // with a 32 MiB per-file bound. Doing that inside composition blocked the main thread on the
    // first Studio frame and on every dataVersion bump, so the whole snapshot is loaded off the
    // main thread and the page reports a loading state until the real data exists.
    val studioData by produceState<StudioData?>(initialValue = null, dataVersion) {
        value = withContext(Dispatchers.IO) {
            StudioData(
                metadata = store.metadata(),
                transcripts = store.transcripts(),
                watchEvents = store.watchEvents(),
                models = modelStore.installed(),
                userCollections = store.userCollections(),
                settings = store.settings()
            )
        }
    }
    // The active player item is a valid work target even when it is not in the
    // scanned library (VIEW/SEND, SAF pick, folder outside MediaStore). Never
    // substitute an unrelated library video for it.
    val activePlayerVideo = playerUi.mediaUri?.toString()?.takeIf { it.isNotBlank() }?.let { raw ->
        state.videos.firstOrNull { MediaIdentity.same(it.uri, raw) }
            ?: LibraryVideo(uri = raw, displayName = playerUi.displayName, sizeBytes = 0L, lastModified = 0L)
    }
    val selectedVideo = when {
        selectedUri.isBlank() -> activePlayerVideo
        else -> state.videos.firstOrNull { MediaIdentity.same(it.uri, selectedUri) }
            ?: activePlayerVideo?.takeIf { MediaIdentity.same(it.uri, selectedUri) }
    }
    val selectableVideos = remember(state.videos, activePlayerVideo) {
        if (activePlayerVideo == null ||
            state.videos.any { MediaIdentity.same(it.uri, activePlayerVideo.uri) }
        ) {
            state.videos
        } else {
            listOf(activePlayerVideo) + state.videos
        }
    }

    BackHandler(enabled = page != StudioPage.HOME) { page = StudioPage.HOME }

    val data = studioData
    if (data == null) {
        Box(modifier = modifier.fillMaxSize()) {
            OsInlineState(
                message = "در حال خواندن دادهٔ استودیو…",
                tone = OsInlineTone.LOADING,
                modifier = Modifier.fillMaxWidth().padding(OsDimens.screenPadding)
            )
        }
        return
    }
    val metadata = data.metadata
    val transcripts = data.transcripts
    val watchEvents = data.watchEvents
    val models = data.models
    val userCollections = data.userCollections
    val settings = data.settings

    Box(modifier = modifier.fillMaxSize()) {
        when (page) {
            StudioPage.HOME -> StudioHub(
                state = state,
                playerUi = playerUi,
                experienceMode = experienceMode,
                onOpen = { page = it }
            )
            StudioPage.AI -> AiStudioScreen(
                videos = selectableVideos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                store = store,
                modelStore = modelStore,
                models = models,
                onChanged = { dataVersion++ },
                onOpenSubtitles = { page = StudioPage.SUBTITLES },
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.SUBTITLES -> SubtitleWorkspaceScreen(
                videos = selectableVideos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                transcripts = transcripts,
                store = store,
                onChanged = { dataVersion++ },
                onJumpTo = actions.onJumpTo,
                onAttachSubtitle = actions.onAttachSubtitle,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.QUEUE -> ProcessingQueueScreen(
                onBack = { page = StudioPage.HOME },
                onOpenModelCenter = { page = StudioPage.AI }
            )
            StudioPage.SEARCH -> TranscriptSearchScreen(
                videos = state.videos,
                transcripts = transcripts,
                onJumpTo = actions.onJumpTo,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.CHAPTERS -> ChapterScreen(
                videos = state.videos,
                transcripts = transcripts,
                onJumpTo = actions.onJumpTo,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.METADATA -> MetadataScreen(
                videos = selectableVideos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                store = store,
                metadata = metadata,
                onChanged = { dataVersion++ },
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.COLLECTIONS -> CollectionsScreen(
                state = state,
                metadata = metadata,
                userCollections = userCollections,
                store = store,
                onPlay = actions.onPlay,
                onChanged = { dataVersion++ },
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.STORAGE -> StorageScreen(
                videos = state.videos,
                onPlay = actions.onPlay,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.ANALYTICS -> AnalyticsScreen(
                events = watchEvents,
                videos = state.videos,
                onClear = {
                    store.clearWatchHistory()
                    dataVersion++
                },
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.BACKUP -> BackupScreen(
                state = state,
                metadata = metadata,
                transcripts = transcripts,
                settings = settings,
                store = store,
                onChanged = { dataVersion++ },
                onRestored = actions.onLibraryRestored,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.HEALTH -> HealthScreen(
                context = context,
                state = state,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.VAULT -> VaultScreen(
                onPlayVault = actions.onPlayVault,
                onBack = { page = StudioPage.HOME },
                vaultLock = appLock
            )
            StudioPage.LEARNING -> LearningScreen(
                videos = selectableVideos,
                transcripts = transcripts,
                onJumpTo = actions.onJumpTo,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.QUALITY -> SubtitleWorkspaceScreen(
                videos = selectableVideos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                transcripts = transcripts,
                store = store,
                onChanged = { dataVersion++ },
                onJumpTo = actions.onJumpTo,
                onAttachSubtitle = actions.onAttachSubtitle,
                onBack = { page = StudioPage.HOME },
                initialTab = com.path.player.ui.os6.SubtitleWorkspaceTab.QUALITY
            )
            StudioPage.EXPORT -> MediaExportScreen(
                videos = selectableVideos,
                onPlay = actions.onPlay,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.ADVANCED -> AdvancedEnginesScreen(
                videos = selectableVideos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                transcripts = transcripts,
                onRemoteCommand = onRemoteCommand,
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.CAPABILITIES -> CapabilityMatrixScreen(
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.CAST_INFO -> DeferredFeatureScreen(
                title = "ارسال به تلویزیون",
                reason = "بدون کتابخانهٔ پروتکل واقعی (مانند Cast SDK یا DLNA) و بدون سرویس پولی، OS کنترل تلویزیون را شبیه‌سازی نمی‌کند. پخش‌کنندهٔ محلی و پس‌زمینه در همین دستگاه کار می‌کند.",
                nextStep = "در نسخهٔ بعد: یکپارچه‌سازی DLNA/UPnP متن‌باز و آزمون با تلویزیون واقعی؛ تا آن زمان دکمهٔ جعلی نمایش داده نمی‌شود.",
                onBack = { page = StudioPage.HOME }
            )
        }
    }
}

@Composable
private fun StudioHub(
    state: LibraryUiState,
    playerUi: PlayerUiState,
    experienceMode: OsExperienceMode,
    onOpen: (StudioPage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 12.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            com.path.player.ui.components.Os6PageHeader(
                eyebrow = com.path.player.designsystem.OsIdentity.EYEBROW_STUDIO,
                title = "مدیریت OS ۴٫۱",
                subtitle = "مدل، کتابخانه و امنیت؛ ابزارهای پخش از دکمهٔ شناور درون پخش‌کننده در دسترس‌اند."
            )
        }
        item {
            OsSpatialSurface(
                shape = RoundedCornerShape(18.dp),
                depth = OsDepth.BASE,
                color = OsPalette.accentContainer,
                borderColor = OsPalette.accent.copy(alpha = 0.35f)
            ) {
                Row(Modifier.fillMaxWidth().padding(OsSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "هوش محلی، بدون حساب و هزینه. قابلیت بدون موتور یا مدل، صادقانه غیرفعال نشان داده می‌شود.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (state.videos.isEmpty()) {
            item {
                StudioCard {
                    Text("هنوز ویدیویی در کتابخانه نیست", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "برای استفاده از زیرنویس، جست‌وجو و فراداده، ابتدا از کتابخانه ویدیوها را اسکن کن یا یک پوشه انتخاب کن.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item { OsSectionHeader("مدیریت اصلی", eyebrow = "مدیریت") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.Subtitles,
                    title = "استودیوی زیرنویس",
                    subtitle = "ساخت خودکار، ویرایش و خروجی",
                    badge = "فعال",
                    onClick = { onOpen(StudioPage.SUBTITLES) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "مرکز مدل هوش مصنوعی",
                    subtitle = "نصب یک‌ضربه‌ای مدل Vosk",
                    badge = "مدل‌محور",
                    onClick = { onOpen(StudioPage.AI) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.Lock,
                    title = "گنجینهٔ خصوصی",
                    subtitle = "AES-256-GCM با Keystore",
                    badge = "رمزنگاری واقعی",
                    onClick = { onOpen(StudioPage.VAULT) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.School,
                    title = "حالت یادگیری",
                    subtitle = "کارت مرور و پرسش از متن",
                    badge = "محلی",
                    onClick = { onOpen(StudioPage.LEARNING) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            StudioFeatureCard(
                icon = Icons.Outlined.Memory,
                title = "موتورهای پیشرفتهٔ OS 4.1",
                subtitle = "تفکیک گویندگان، پرسش تصویری، تبدیل ویدیو، همگام‌سازی و افزونه",
                badge = "موتور واقعی",
                onClick = { onOpen(StudioPage.ADVANCED) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            StudioFeatureCard(
                icon = Icons.Outlined.Spellcheck,
                title = "کیفیت زیرنویس و واژه‌نامه",
                subtitle = "خوانایی، همپوشانی، واژه‌های پرتکرار، نوبت گفتار و ادغام",
                badge = "تحلیل واقعی",
                onClick = { onOpen(StudioPage.QUALITY) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            StudioFeatureCard(
                icon = Icons.Outlined.ContentCut,
                title = "برش و خروجی رسانه",
                subtitle = "برش بدون کدگذاری مجدد و استخراج صدا",
                badge = "موتور دستگاه",
                onClick = { onOpen(StudioPage.EXPORT) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (OsExperiencePolicy.showsStudioTools(experienceMode)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioFeatureCard(
                        icon = Icons.AutoMirrored.Outlined.ManageSearch,
                        title = "ویرایشگر رونویسی",
                        subtitle = "جست‌وجو در متن و پرش به زمان",
                        badge = "فعال",
                        onClick = { onOpen(StudioPage.SEARCH) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioFeatureCard(
                        icon = Icons.Outlined.Queue,
                        title = "صف پردازش",
                        subtitle = "وضعیت زندهٔ رونویسی",
                        badge = "زنده",
                        onClick = { onOpen(StudioPage.QUEUE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item { OsSectionHeader("ابزارهای بیشتر", eyebrow = "بیشتر") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioFeatureCard(
                        icon = Icons.AutoMirrored.Outlined.Segment,
                        title = "فصل‌بندی",
                        subtitle = "بازه‌های زمانی",
                        badge = "پایه",
                        onClick = { onOpen(StudioPage.CHAPTERS) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioFeatureCard(
                        icon = Icons.Outlined.Movie,
                        title = "فراداده",
                        subtitle = "عنوان، سال و ژانر",
                        badge = "کاربر",
                        onClick = { onOpen(StudioPage.METADATA) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioFeatureCard(
                        icon = Icons.Outlined.Bookmarks,
                        title = "مجموعه‌ها",
                        subtitle = "قانون‌محور",
                        badge = "هوشمند",
                        onClick = { onOpen(StudioPage.COLLECTIONS) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioFeatureCard(
                        icon = Icons.Outlined.SdStorage,
                        title = "ابزار حافظه",
                        subtitle = "حجیم و تکراری",
                        badge = "فقط خواندن",
                        onClick = { onOpen(StudioPage.STORAGE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioFeatureCard(
                        icon = Icons.Outlined.Analytics,
                        title = "آمار تماشا",
                        subtitle = "امروز و ۳۰ روز",
                        badge = "محلی",
                        onClick = { onOpen(StudioPage.ANALYTICS) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioFeatureCard(
                        icon = Icons.Outlined.Backup,
                        title = "پشتیبان",
                        subtitle = "JSON و بازیابی",
                        badge = "محلی",
                        onClick = { onOpen(StudioPage.BACKUP) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                StudioFeatureCard(
                    icon = Icons.Outlined.HealthAndSafety,
                    title = "سلامت دستگاه",
                    subtitle = "حافظه، کش و بررسی فایل",
                    badge = "تشخیص",
                    onClick = { onOpen(StudioPage.HEALTH) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (OsExperiencePolicy.showsDiagnostics(experienceMode)) {
            item {
                StudioFeatureCard(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "قابلیت‌های OS 4.0",
                    subtitle = "وضعیت واقعی کد و توان دستگاه",
                    badge = "حرفه‌ای",
                    onClick = { onOpen(StudioPage.CAPABILITIES) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item { OsSectionHeader("در دسترس نیست", eyebrow = "در دسترس نیست") }
        item {
            StudioFeatureCard(
                icon = Icons.Outlined.Cast,
                title = "ارسال به TV",
                subtitle = "بدون پروتکل واقعی",
                badge = "غیرفعال",
                onClick = { onOpen(StudioPage.CAST_INFO) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text(
                "وضعیت پخش: ${if (playerUi.hasMedia) playerUi.displayName else "ویدیویی انتخاب نشده"} • ${OsNumbers.count(state.videos.size)} ویدیو",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
internal fun StudioFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OsSpatialSurface(
        modifier = modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).background(osAccentBrush(), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = OsPalette.onAccent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                StudioBadge(badge)
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun StudioBadge(text: String, positive: Boolean = true) {
    val tint = if (positive) OsPalette.accent else OsPalette.warning
    Text(
        text,
        color = tint,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .background(tint.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
internal fun StudioCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            content()
        }
    }
}

@Composable
internal fun VideoSelector(
    videos: List<LibraryVideo>,
    selected: LibraryVideo?,
    onSelect: (LibraryVideo) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(OsSpacing.sm))
            Text(
                selected?.displayName ?: "یک ویدیو انتخاب کن",
                color = OsPalette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(OsNumbers.count(videos.size), color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        }
        Aurora3Menu(expanded = expanded, onDismissRequest = { expanded = false }) {
            videos.take(200).forEach { video ->
                Aurora3MenuItem(
                    text = video.displayName,
                    selected = video == selected,
                    textMaxLines = 1,
                    onClick = {
                        expanded = false
                        onSelect(video)
                    }
                )
            }
        }
    }
}

@Composable
internal fun DeferredFeatureScreen(
    title: String,
    reason: String,
    nextStep: String,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 100.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        item {
            com.path.player.ui.components.Os6PageHeader(
                eyebrow = com.path.player.designsystem.OsIdentity.EYEBROW_STUDIO,
                title = title,
                subtitle = "در این نسخه فعال نیست",
                onBack = onBack
            )
        }
        item {
            StudioCard {
                OsStatusPill("به تعویق افتاد", positive = false)
                Text(reason, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("گام بعدی: $nextStep", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accentContainer, contentColor = OsPalette.textPrimary)
            ) { Text("بازگشت به استودیو") }
        }
    }
}

internal fun readBoundedSubtitleText(context: Context, uri: Uri): String {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("فایل قابل خواندن نیست.")
    return input.use { com.path.player.subtitles.SubtitleSourceReader.read(it) }
}

internal fun readBoundedText(context: Context, uri: Uri, maxBytes: Int = 10 * 1024 * 1024): String {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("فایل قابل خواندن نیست.")
    return input.use { stream ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { "حجم فایل از حد مجاز بیشتر است." }
            output.write(buffer, 0, read)
        }
        output.toByteArray().toString(Charsets.UTF_8)
    }
}

internal fun writeTextToUri(context: Context, uri: Uri, text: String) {
    context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
        output.write(text.toByteArray(Charsets.UTF_8))
    } ?: throw IllegalStateException("فایل مقصد برای ذخیره باز نشد.")
}

/** Neutral inline note inside a Studio page; delegates to the shared tone-aware body. */
@Composable
internal fun StudioEmpty(message: String, tone: OsInlineTone = OsInlineTone.NEUTRAL) {
    OsInlineState(message, tone = tone)
}
