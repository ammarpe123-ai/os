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
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Segment
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.StudioStore
import com.path.player.ui.LibraryUiState
import com.path.player.ui.PlayerUiState
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill

internal enum class StudioPage {
    HOME,
    AI,
    SUBTITLES,
    SEARCH,
    CHAPTERS,
    METADATA,
    COLLECTIONS,
    STORAGE,
    ANALYTICS,
    BACKUP,
    HEALTH,
    VAULT_INFO,
    CAST_INFO
}

internal data class StudioActions(
    val onPlay: (LibraryVideo) -> Unit,
    val onJumpTo: (LibraryVideo, Long) -> Unit,
    val onAttachSubtitle: (String, ByteArray) -> Unit,
    val onLibraryRestored: () -> Unit
)

@Composable
internal fun StudioScreen(
    state: LibraryUiState,
    playerUi: PlayerUiState,
    actions: StudioActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember { StudioStore(context) }
    val modelStore = remember { LocalModelPackageStore(context) }
    var page by rememberSaveable { mutableStateOf(StudioPage.HOME) }
    var dataVersion by remember { mutableIntStateOf(0) }
    var selectedUri by rememberSaveable {
        mutableStateOf(playerUi.mediaUri?.toString() ?: state.videos.firstOrNull()?.uri.orEmpty())
    }
    val metadata = remember(dataVersion) { store.metadata() }
    val transcripts = remember(dataVersion) { store.transcripts() }
    val watchEvents = remember(dataVersion) { store.watchEvents() }
    val models = remember(dataVersion) { modelStore.installed() }
    val userCollections = remember(dataVersion) { store.userCollections() }
    val settings = remember(dataVersion) { store.settings() }
    val selectedVideo = state.videos.firstOrNull { it.uri == selectedUri }
        ?: state.videos.firstOrNull()

    BackHandler(enabled = page != StudioPage.HOME) { page = StudioPage.HOME }

    Box(modifier = modifier.fillMaxSize()) {
        when (page) {
            StudioPage.HOME -> StudioHub(
                state = state,
                playerUi = playerUi,
                onOpen = { page = it }
            )
            StudioPage.AI -> AiStudioScreen(
                videos = state.videos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                store = store,
                modelStore = modelStore,
                models = models,
                onChanged = { dataVersion++ },
                onOpenSubtitles = { page = StudioPage.SUBTITLES },
                onBack = { page = StudioPage.HOME }
            )
            StudioPage.SUBTITLES -> SubtitleStudioScreen(
                videos = state.videos,
                selectedVideo = selectedVideo,
                onSelectVideo = { selectedUri = it.uri },
                store = store,
                onChanged = { dataVersion++ },
                onJumpTo = actions.onJumpTo,
                onAttachSubtitle = actions.onAttachSubtitle,
                onBack = { page = StudioPage.HOME }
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
                videos = state.videos,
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
            StudioPage.VAULT_INFO -> DeferredFeatureScreen(
                title = "گنجینهٔ خصوصی",
                reason = "رمزنگاری واقعی فایل رسانه، مدیریت قفل بیومتریک/PIN و بازسازی مسیر فایل هنوز در این نسخه پیاده‌سازی نشده است. OS 2.0 Phase 1 فایل‌ها را فقط «پنهان» نمی‌کند و ادعای رمزنگاری نمی‌کند.",
                nextStep = "در نسخهٔ بعد: استفاده از Android Keystore + EncryptedFile، انتقال صریح با تأیید کاربر، آزمون بازیابی و سیاست حذف امن.",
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
    onOpen: (StudioPage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 18.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OsScreenHeader(
                title = "استودیو OS 2.0",
                subtitle = "زیرنویس، جست‌وجو، فراداده و ابزارهای آفلاین روی همین دستگاه"
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = OsPalette.accentContainer,
                border = BorderStroke(1.dp, OsPalette.accent.copy(alpha = 0.35f))
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("هوش محلی، بدون حساب و بدون هزینه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "همهٔ داده‌های استودیو در حافظهٔ خصوصی برنامه می‌مانند. قابلیت‌هایی که موتور یا مدل ندارند، صادقانه غیرفعال نشان داده می‌شوند.",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        if (state.videos.isEmpty()) {
            item {
                StudioCard {
                    Text("هنوز ویدیویی در کتابخانه نیست", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "برای استفاده از زیرنویس، جست‌وجو و فراداده، ابتدا از بخش کتابخانه ویدیوها را اسکن کن یا یک پوشه انتخاب کن.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item {
            OsSectionHeader("ابزارهای اصلی", "PHASE 1")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "AI Studio",
                    subtitle = "مدیر مدل، وضعیت گفتار و ترجمه",
                    badge = "مدل‌محور",
                    onClick = { onOpen(StudioPage.AI) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.Subtitles,
                    title = "Subtitle Studio",
                    subtitle = "ویرایش، زمان‌بندی و خروجی SRT/VTT",
                    badge = "فعال",
                    onClick = { onOpen(StudioPage.SUBTITLES) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.ManageSearch,
                    title = "جست‌وجو در ویدیو",
                    subtitle = "متن زیرنویس و پرش به زمان",
                    badge = "فعال",
                    onClick = { onOpen(StudioPage.SEARCH) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.Segment,
                    title = "فصل‌بندی",
                    subtitle = "بازه‌های مبتنی بر فاصلهٔ زمانی",
                    badge = "پایه",
                    onClick = { onOpen(StudioPage.CHAPTERS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.Movie,
                    title = "فراداده",
                    subtitle = "عنوان، سال، ژانر و مجموعه",
                    badge = "کاربر",
                    onClick = { onOpen(StudioPage.METADATA) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.Bookmarks,
                    title = "مجموعه‌های هوشمند",
                    subtitle = "ناتمام، آموزشی، حجیم و…",
                    badge = "قانون‌محور",
                    onClick = { onOpen(StudioPage.COLLECTIONS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.SdStorage,
                    title = "ابزار حافظه",
                    subtitle = "پوشه‌ها، فایل‌های حجیم و تکراری",
                    badge = "فقط خواندن",
                    onClick = { onOpen(StudioPage.STORAGE) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.Analytics,
                    title = "آمار تماشا",
                    subtitle = "امروز، هفت روز و سی روز",
                    badge = "محلی",
                    onClick = { onOpen(StudioPage.ANALYTICS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.Backup,
                    title = "پشتیبان و بازیابی",
                    subtitle = "تنظیمات، تاریخچه و فراداده",
                    badge = "JSON",
                    onClick = { onOpen(StudioPage.BACKUP) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.HealthAndSafety,
                    title = "سلامت دستگاه",
                    subtitle = "حافظه، کش و بررسی فایل",
                    badge = "تشخیص",
                    onClick = { onOpen(StudioPage.HEALTH) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item { OsSectionHeader("قابلیت‌های به‌تعویق‌افتاده", "DEFERRED") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioFeatureCard(
                    icon = Icons.Outlined.Lock,
                    title = "گنجینهٔ خصوصی",
                    subtitle = "نیازمند رمزنگاری واقعی",
                    badge = "غیرفعال",
                    onClick = { onOpen(StudioPage.VAULT_INFO) },
                    modifier = Modifier.weight(1f)
                )
                StudioFeatureCard(
                    icon = Icons.Outlined.Cast,
                    title = "ارسال به TV",
                    subtitle = "بدون پروتکل واقعی",
                    badge = "غیرفعال",
                    onClick = { onOpen(StudioPage.CAST_INFO) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Text(
                "وضعیت فعلی پخش: ${if (playerUi.hasMedia) playerUi.displayName else "ویدیویی انتخاب نشده"} • ${state.videos.size} ویدیو در کتابخانه",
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
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).background(OsPalette.accentContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(20.dp))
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
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun StudioSubHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت", tint = OsPalette.textPrimary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
        }
        trailing?.invoke()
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
            Spacer(Modifier.width(8.dp))
            Text(
                selected?.displayName ?: "یک ویدیو انتخاب کن",
                color = OsPalette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text("${videos.size}", color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            videos.take(200).forEach { video ->
                DropdownMenuItem(
                    text = {
                        Text(
                            video.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { StudioSubHeader(title, "در این نسخه فعال نیست", onBack) }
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

@Composable
internal fun StudioEmpty(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = OsPalette.surface,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Text(
            message,
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth().padding(14.dp)
        )
    }
}
