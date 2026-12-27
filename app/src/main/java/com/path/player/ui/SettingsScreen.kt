package com.path.player.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.ui.AspectRatioFrameLayout
import com.path.player.BuildConfig
import com.path.player.DeviceCodecInventoryPanel
import com.path.player.PlaybackRecoveryEvent
import com.path.player.SubtitleAppearance
import com.path.player.SubtitleEdgeStyle
import com.path.player.SubtitleTextColor
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsAccent
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsDensity
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsLibraryView
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsThemeMode
import com.path.player.designsystem.osColors
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.os4.OsExperienceMode
import com.path.player.security.lock.AppLockPolicy
import com.path.player.security.lock.AppLockScope
import com.path.player.security.lock.AppLockSettings
import com.path.player.security.lock.AppLockTimeout
import com.path.player.security.lock.DeviceCredentialGate
import kotlin.math.roundToInt
import com.path.player.os4.OsExperiencePolicy
import com.path.player.feature.player.OsGestureMode
import com.path.player.feature.player.OsPlayerControlScale
import com.path.player.feature.player.PlaybackProfile
import com.path.player.feature.player.PlayerBehaviorPreferences
import com.path.player.services.OnlineSubtitleSearchPanel
import com.path.player.services.OsSpeechRecognitionPanel
import com.path.player.services.OsSubtitleTranslationPanel
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsInputField
import com.path.player.ui.aurora2.AuroraSettingsModel
import com.path.player.ui.aurora2.AuroraSettingsSection
import com.path.player.ui.components.AuroraNotice
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsSectionCard
import com.path.player.ui.components.OsPrimaryButton
import com.path.player.ui.components.OsSecondaryButton
import com.path.player.ui.components.OsSwitchRow
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsSegmentedControl
import com.path.player.ui.components.OsSettingRow
import com.path.player.ui.components.OsStatusPill

private val playbackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 2.5f, 3f, 4f)

private val resizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "تناسب",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "پرکردن",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "بزرگ‌نمایی",
    AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH to "عرض ثابت",
    AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT to "ارتفاع ثابت"
)

@Composable
internal fun SettingsScreen(
    state: LibraryUiState,
    player: PlayerUiState,
    appearance: OsAppearance,
    onAppearanceChange: (OsAppearance) -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onOrientation: (PlayerOrientationMode) -> Unit,
    onResizeMode: (Int) -> Unit,
    onPlaybackSpeed: (Float) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onOpenHistory: () -> Unit,
    onDownloadSubtitle: (String, ByteArray) -> Unit,
    onSaveTranslatedSubtitle: (String, ByteArray) -> Unit,
    onSaveTranscript: (String, ByteArray) -> Unit,
    personalization: OsPersonalizationState,
    personalizationActions: OsPersonalizationActions,
    modifier: Modifier = Modifier,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT,
    appLock: AppLockSettings = AppLockSettings.DEFAULT,
    onAppLockChange: (AppLockSettings) -> Unit = {},
    onOpenAgs: () -> Unit = {}
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    val density = LocalOsDensity.current
    fun visible(section: AuroraSettingsSection): Boolean =
        AuroraSettingsModel.matches(settingsQuery, section)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding(density),
            end = OsDimens.screenPadding(density),
            top = 14.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsDimens.cardGap(density))
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_SETTINGS,
                title = "تنظیمات",
                subtitle = "ظاهر، پخش، زیرنویس و حریم خصوصی — همه روی همین دستگاه"
            )
        }
        item {
            OsInputField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                placeholder = "جست‌وجو در تنظیمات",
                leadingIcon = Icons.Outlined.Search,
                trailing = if (settingsQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { settingsQuery = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "پاک‌کردن جست‌وجو", tint = OsPalette.textMuted)
                        }
                    }
                } else null
            )
        }
        if (!AuroraSettingsModel.hasResults(settingsQuery)) {
            item {
                Text(
                    "بخشی با «$settingsQuery» پیدا نشد. عبارت دیگری امتحان کن.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (visible(AuroraSettingsSection.EXPERIENCE)) {
        item { OsSectionHeader("حالت تجربه", eyebrow = "تجربه") }
        item {
            OsSectionCard(
                title = "سطح تجربهٔ OS",
                subtitle = experienceMode.description,
                icon = Icons.Outlined.Settings
            ) {
                OsSegmentedControl(
                    options = OsExperienceMode.entries,
                    selected = experienceMode,
                    label = { it.label },
                    onSelect = { onAppearanceChange(appearance.copy(experienceMode = it)) }
                )
                Text(
                    "حالت ساده ناوبری را کوتاه می‌کند؛ قابلیت‌هایی که خودت روشن کرده‌ای حذف نمی‌شوند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            OsSectionCard(
                title = "راهنمای شروع سریع",
                subtitle = "نکته‌های کتابخانه، پخش و زیرنویس را دوباره ببین",
                icon = Icons.Outlined.Info
            ) {
                Text(
                    "اگر راهنما را بستی، از اینجا می‌توانی کارت شروع سریع را در خانه دوباره فعال کنی.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = personalizationActions.onResetOnboarding,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("نمایش دوبارهٔ راهنما")
                }
            }
        }

        }
        if (visible(AuroraSettingsSection.APPEARANCE)) {
        item { OsSectionHeader("شخصی‌سازی", eyebrow = "ظاهر") }
        item {
            OsSectionCard(
                title = "تم و رنگ",
                subtitle = "تغییرات فوراً روی همهٔ صفحه‌ها اعمال می‌شود",
                icon = Icons.Outlined.Palette
            ) {
                Text("حالت نمایش", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                OsSegmentedControl(
                    options = OsThemeMode.entries,
                    selected = appearance.themeMode,
                    label = { it.label },
                    onSelect = { onAppearanceChange(appearance.copy(themeMode = it)) }
                )
                Spacer(Modifier.size(2.dp))
                Text("رنگ تأکیدی", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.selectableGroup()
                ) {
                    OsAccent.entries.forEach { accent ->
                        AccentSwatch(
                            accent = accent,
                            isDark = OsPalette.isDark,
                            selected = appearance.accent == accent,
                            onClick = { onAppearanceChange(appearance.copy(accent = accent)) }
                        )
                    }
                }
                Spacer(Modifier.size(2.dp))
                Text("تراکم چیدمان", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                OsSegmentedControl(
                    options = OsDensity.entries,
                    selected = appearance.density,
                    label = { it.label },
                    onSelect = { onAppearanceChange(appearance.copy(density = it)) }
                )
                Text("نمای پیش‌فرض کتابخانه", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                OsSegmentedControl(
                    options = OsLibraryView.entries,
                    selected = appearance.libraryView,
                    label = { it.label },
                    onSelect = { onAppearanceChange(appearance.copy(libraryView = it)) }
                )
            }
        }
        item {
            OsSectionCard(
                title = "حرکت و پوشه‌ها",
                subtitle = "کاهش انیمیشن و کنترل پوشه‌های مخفی",
                icon = Icons.Outlined.Settings
            ) {
                OsSwitchRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "کاهش حرکت",
                    subtitle = "انیمیشن‌های تزئینی حذف می‌شوند؛ پخش دست‌نخورده می‌ماند",
                    checked = appearance.reducedMotion,
                    onCheckedChange = { onAppearanceChange(appearance.copy(reducedMotion = it)) }
                )
                OsSwitchRow(
                    icon = Icons.Outlined.FolderOpen,
                    title = "نمایش پوشه‌های مخفی",
                    subtitle = "پوشه‌هایی که با نقطه یا زیرخط شروع می‌شوند",
                    checked = appearance.showHiddenFolders,
                    onCheckedChange = { onAppearanceChange(appearance.copy(showHiddenFolders = it)) }
                )
            }
        }

        }
        if (visible(AuroraSettingsSection.GRAPHICS)) {
        item { OsSectionHeader("گرافیک و فضای بصری", eyebrow = "AGS") }
        item {
            OsSectionCard(
                title = "مرکز گرافیک AGS",
                subtitle = "پروفایل‌های ظاهری، عمق، جلوه‌ها و عیب‌یابی گرافیک",
                icon = Icons.Outlined.Tune
            ) {
                Text(
                    "ظاهر، درخشش محیطی، شفافیت شیشه و تناسب تصویر را در یک مرکز واحد مدیریت کن. " +
                        "هر پروفایل پیکربندی مستقل خودش را دارد و هیچ تنظیمی بدون تأیید تو جایگزین نمی‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onOpenAgs, modifier = Modifier.fillMaxWidth()) {
                    Text("بازکردن مرکز گرافیک AGS")
                }
            }
        }

        }
        if (visible(AuroraSettingsSection.SUBTITLES)) {
        item { OsSectionHeader("ظاهر زیرنویس", eyebrow = "زیرنویس") }
        item {
            SubtitleAppearanceSettings(
                appearance = player.subtitleAppearance,
                onChange = onSubtitleAppearance,
                onReset = { onSubtitleAppearance(SubtitleAppearance.DEFAULT) }
            )
        }

        }
        if (visible(AuroraSettingsSection.PLAYBACK)) {
        item { OsSectionHeader("پخش", eyebrow = "پخش") }
        item {
            OsSectionCard(
                title = "تنظیمات پیش‌فرض پخش",
                subtitle = "این مقادیر روی ویدیوی بعدی هم اعمال می‌شوند",
                icon = Icons.Outlined.Speed
            ) {
                Text("سرعت پخش", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                playbackSpeeds.chunked(5).forEach { rowSpeeds ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                        rowSpeeds.forEach { speed ->
                            OsFilterChip(
                                text = OsBidiText.isolateLtr(if (speed == 1f) "1×" else "${speed}×"),
                                selected = kotlin.math.abs(player.speed - speed) < 0.01f,
                                onClick = { onPlaybackSpeed(speed) }
                            )
                        }
                    }
                }
                Spacer(Modifier.size(2.dp))
                Text("اندازهٔ تصویر", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                    resizeModes.forEach { (mode, label) ->
                        OsFilterChip(
                            text = label,
                            selected = player.resizeMode == mode,
                            onClick = { onResizeMode(mode) }
                        )
                    }
                }
                Spacer(Modifier.size(2.dp))
                Text("جهت صفحه در تمام‌صفحه", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    PlayerOrientationMode.entries.forEach { mode ->
                        OsFilterChip(
                            text = mode.label,
                            selected = player.orientationMode == mode,
                            onClick = { onOrientation(mode) }
                        )
                    }
                }
                Text(
                    "این تنظیم فقط وقتی وارد پخش تمام‌صفحه می‌شوی اعمال می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            PlayerBehaviorCard(
                behavior = personalization.playerBehavior,
                profile = personalization.playbackProfile,
                onBehaviorChange = personalizationActions.onPlayerBehaviorChange,
                onProfileChange = personalizationActions.onProfileChange
            )
        }

        }
        if (visible(AuroraSettingsSection.LIBRARY)) {
        item { OsSectionHeader("کتابخانه و حافظه", eyebrow = "کتابخانه") }
        item {
            OsSectionCard(
                title = "اسکن رسانهٔ دستگاه",
                subtitle = "${OsNumbers.count(state.videos.size)} ویدیو در فهرست • ${OsNumbers.count(state.favorites.size)} علاقه‌مندی",
                icon = Icons.Outlined.Refresh,
                trailing = {
                    OsStatusPill(
                        text = if (state.deviceAccessGranted) "فعال" else "بدون اجازه",
                        positive = state.deviceAccessGranted
                    )
                }
            ) {
                OsPrimaryButton(
                    text = if (state.isDeviceScanning) "در حال اسکن…" else "اسکن دوبارهٔ دستگاه",
                    onClick = onScanDevice,
                    enabled = !state.isDeviceScanning,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Refresh
                )
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OsSecondaryButton(
                        text = if (state.folderSelected) "تغییر پوشه" else "انتخاب پوشه",
                        onClick = onChooseFolder,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.FolderOpen
                    )
                    if (state.folderSelected) {
                        OsSecondaryButton(
                            text = if (state.isFolderScanning) "در حال اسکن" else "بازخوانی",
                            onClick = onRescanFolder,
                            enabled = !state.isFolderScanning
                        )
                    }
                }
                if (state.folderSelected) {
                    TextButton(onClick = onClearFolder) { Text("حذف پوشه از OS", color = OsPalette.error) }
                }
                if (state.deviceErrorMessage != null) OsErrorCard(state.deviceErrorMessage)
                if (state.folderErrorMessage != null) OsErrorCard(state.folderErrorMessage)
            }
        }

        item {
            TextButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = OsPalette.accent)
                Spacer(Modifier.width(7.dp))
                Text("بازکردن تاریخچهٔ کامل تماشا", color = OsPalette.accent)
            }
        }

        }
        val disclosure = AuroraSettingsModel.disclosure(
            mode = experienceMode,
            query = settingsQuery,
            advancedExpanded = advancedExpanded
        )
        if (disclosure.showAdvancedGroup) {
            item {
                ExpandableHeader(
                    icon = Icons.Outlined.Tune,
                    title = "پیشرفته",
                    subtitle = "ابزارهای آنلاین، تشخیص و گزارش‌های پخش",
                    expanded = disclosure.advancedExpanded,
                    onToggle = { advancedExpanded = !disclosure.advancedExpanded }
                )
            }
            item {
                AnimatedVisibility(visible = disclosure.advancedExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(OsSpacing.md)) {
                        if (visible(AuroraSettingsSection.ONLINE)) {
                            OsSpatialSurface(
                                shape = MaterialTheme.shapes.medium,
                                depth = OsDepth.BASE,
                                color = OsPalette.surface
                            ) {
                                Text(
                                    "این ابزارها آفلاین کار نمی‌کنند و به یک سرور HTTPS سازگار با OS نیاز دارند. " +
                                        "کلید سرویس‌دهنده هرگز در برنامه ذخیره نمی‌شود و چیزی بدون تأیید تو ارسال نمی‌شود.",
                                    color = OsPalette.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(13.dp)
                                )
                            }
                            OnlineSubtitleSearchPanel(
                                currentVideoTitle = player.displayName,
                                onDownload = onDownloadSubtitle
                            )
                            OsSubtitleTranslationPanel(
                                sourceUri = player.subtitleUri,
                                onSave = onSaveTranslatedSubtitle
                            )
                            OsSpeechRecognitionPanel(onSave = onSaveTranscript)
                        }
                        if (visible(AuroraSettingsSection.DIAGNOSTICS) &&
                            OsExperiencePolicy.showsDiagnostics(experienceMode)
                        ) {
                            DeviceCodecInventoryPanel()
                            RecoveryHistoryCard(player.recoveryEvents)
                        }
                    }
                }
            }
        } else if (disclosure.showSimpleRemedy) {
            item {
                AuroraNotice(
                    title = "ابزارهای پیشرفته پنهان است",
                    message = "حالت تجربه روی «ساده» است؛ ابزارهای آنلاین و گزارش‌های تشخیص در " +
                        "حالت «پیشرفته» یا «حرفه‌ای» نمایش داده می‌شوند. قابلیت‌هایی که روشن کرده‌ای حذف نمی‌شوند.",
                    actionLabel = "تغییر حالت تجربه",
                    onAction = {
                        onAppearanceChange(appearance.copy(experienceMode = OsExperienceMode.ADVANCED))
                    }
                )
            }
        }

        if (visible(AuroraSettingsSection.SECURITY)) {
        item { OsSectionHeader("امنیت و قفل", eyebrow = "امنیت") }
        item {
            val context = LocalContext.current
            val gate = remember(context) { DeviceCredentialGate(context) }
            var secureCheck by remember { mutableIntStateOf(0) }
            var lockHint by remember { mutableStateOf<String?>(null) }
            val deviceSecure = remember(context, secureCheck) { gate.isDeviceSecure() }
            OsSectionCard(
                title = "قفل برنامه",
                subtitle = AppLockPolicy.statusLabel(appLock, deviceSecure),
                icon = Icons.Outlined.Lock,
                trailing = {
                    OsStatusPill(
                        text = if (appLock.isEnabled) "فعال" else "خاموش",
                        positive = appLock.isEnabled
                    )
                }
            ) {
                Text(
                    "سطح قفل",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OsSegmentedControl(
                    options = AppLockScope.entries,
                    selected = appLock.scope,
                    label = { it.label },
                    onSelect = { scope ->
                        if (!AppLockPolicy.isUsable(appLock.copy(scope = scope), deviceSecure)) {
                            lockHint = "برای فعال‌کردن قفل، ابتدا قفل صفحهٔ دستگاه را تنظیم کن."
                        } else {
                            lockHint = null
                            onAppLockChange(appLock.copy(scope = scope))
                        }
                    }
                )
                if (lockHint != null) {
                    Text(
                        lockHint.orEmpty(),
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    appLock.scope.description,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (appLock.isEnabled) {
                    Text(
                        "بازگشت به برنامه پس از",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OsSegmentedControl(
                        options = AppLockTimeout.entries,
                        selected = appLock.timeout,
                        label = { it.label },
                        onSelect = { onAppLockChange(appLock.copy(timeout = it)) }
                    )
                }
                if (!deviceSecure) {
                    Text(
                        "قفل صفحه برای این دستگاه تنظیم نشده است. تا وقتی PIN، الگو یا رمز تعیین نکنی، OS نمی‌تواند قفل را اجرا کند.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    ) { Text("بازکردن تنظیمات امنیتی اندروید") }
                    TextButton(onClick = { secureCheck++ }) {
                        Text("بررسی دوبارهٔ قفل دستگاه", color = OsPalette.accent)
                    }
                    if (appLock.isEnabled) {
                        OutlinedButton(onClick = { onAppLockChange(appLock.copy(scope = AppLockScope.OFF)) }) {
                            Text("خاموش‌کردن قفل برنامه")
                        }
                    }
                }
                Text(
                    "این قفل رابط برنامه را می‌بندد و از سیستم برای تأیید استفاده می‌کند؛ فرادادهٔ کتابخانه رمزنگاری نمی‌شود. گنجینهٔ خصوصی جداگانه با AES-256-GCM رمز می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        }
        if (visible(AuroraSettingsSection.ABOUT)) {
        item { OsSectionHeader("دربارهٔ OS", eyebrow = "درباره") }
        item {
            OsSectionCard(
                title = OsIdentity.PRODUCT_NAME,
                subtitle = "نسخهٔ نصب‌شدهٔ اندروید " +
                    OsBidiText.isolateLtr(BuildConfig.VERSION_NAME) + " • بستهٔ " +
                    OsBidiText.isolateLtr(BuildConfig.APPLICATION_ID),
                icon = Icons.Outlined.Info
            ) {
                Text(
                    "پخش‌کنندهٔ آفلاین‌محور اندروید. کتابخانه، تاریخچه، علاقه‌مندی‌ها و فهرست‌های پخش روی همین دستگاه نگه‌داری می‌شوند.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    OsIdentity.IDENTITY_LINE_FA,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OsStatusPill("آفلاین‌محور", icon = Icons.Outlined.Info)
                    OsStatusPill("بدون تبلیغ", icon = Icons.Outlined.AutoAwesome)
                }
            }
        }

        item {
            Text(
                "OS هیچ فایل رسانه‌ای را بدون انتخاب یا اجازهٔ تو نمی‌خواند و DRM، پرداخت یا محدودیت سرویس‌دهنده را دور نمی‌زند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        }
    }
}

@Composable
private fun AccentSwatch(
    accent: OsAccent,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = osColors(isDark = isDark, accent = accent)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OsSpacing.xs),
        // The swatch alone is colour-only and carries no name: the whole cell is the target and
        // is announced as a named radio option with its real selection state.
        modifier = Modifier
            .defaultMinSize(minWidth = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "رنگ تأکیدی ${accent.label}"
            }
            .padding(vertical = OsSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.accent)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) OsPalette.textPrimary else OsPalette.border,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text("✓", color = colors.onAccent, style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(
            accent.label,
            color = if (selected) OsPalette.accent else OsPalette.textMuted,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ExpandableHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.BASE,
        color = OsPalette.card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    // The chevron alone does not tell a screen reader that this row expands.
                    // Not merged: the inner chevron button stays its own target.
                    stateDescription = if (expanded) "بازشده" else "بسته"
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OsPalette.accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "بستن" else "بازکردن",
                    tint = OsPalette.accent
                )
            }
        }
    }
}

@Composable
internal fun SubtitleAppearanceSettings(
    appearance: SubtitleAppearance,
    onChange: (SubtitleAppearance) -> Unit,
    onReset: () -> Unit
) {
    OsSectionCard(
        title = "زیرنویس",
        subtitle = "اندازه، رنگ و جایگاه متن",
        icon = Icons.Outlined.Subtitles,
        trailing = { TextButton(onClick = onReset) { Text("بازنشانی", color = OsPalette.accent) } }
    ) {
        Text("اندازهٔ نوشته: ${(appearance.fontScale * 100).toInt()}٪", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = appearance.fontScale,
            onValueChange = { onChange(appearance.copy(fontScale = it)) },
            valueRange = 0.75f..1.50f
        )
        val windowInfo = LocalWindowInfo.current
        val density = LocalDensity.current
        val widthDp = with(density) {
            windowInfo.containerSize.width.toDp().value.roundToInt()
        }.takeIf { it > 0 }
        if (widthDp != null) {
            val suggested = OsLayoutMetrics.subtitleScaleForWidth(widthDp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "پیشنهاد برای عرض ${OsBidiText.isolateLtr("$widthDp")}dp: " +
                        OsBidiText.isolateLtr("${(suggested * 100).roundToInt()}٪"),
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onChange(appearance.copy(fontScale = suggested)) }) {
                    Text("اعمال", color = OsPalette.accent)
                }
            }
            Text(
                "این پیشنهاد فقط از عرض صفحه می‌آید و سلیقهٔ تو را جایگزین نمی‌کند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Text("رنگ نوشته", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SubtitleTextColor.entries.forEach { color ->
                OsFilterChip(
                    text = color.label,
                    selected = appearance.textColor == color,
                    onClick = { onChange(appearance.copy(textColor = color)) }
                )
            }
        }
        Text("سبک خوانایی", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SubtitleEdgeStyle.entries.forEach { edge ->
                OsFilterChip(
                    text = edge.label,
                    selected = appearance.edgeStyle == edge,
                    onClick = { onChange(appearance.copy(edgeStyle = edge)) }
                )
            }
        }
        OsSwitchRow(
            icon = Icons.Outlined.FormatBold,
            title = "نوشتهٔ ضخیم",
            subtitle = "وزن بیشتر برای خوانایی روی تصویر روشن",
            checked = appearance.bold,
            onCheckedChange = { onChange(appearance.copy(bold = it)) }
        )
        Text("شفافیت پس‌زمینه: ${(appearance.backgroundOpacity * 100).toInt()}٪", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = appearance.backgroundOpacity,
            onValueChange = { onChange(appearance.copy(backgroundOpacity = it)) },
            valueRange = 0f..0.90f
        )
        Text("ارتفاع از پایین: ${(appearance.bottomPaddingFraction * 100).toInt()}٪", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = appearance.bottomPaddingFraction,
            onValueChange = { onChange(appearance.copy(bottomPaddingFraction = it)) },
            valueRange = 0.02f..0.20f
        )
        Text(
            "ظاهر انتخابی روی زیرنویس‌های SRT، WebVTT و ASS/SSA اعمال می‌شود. " +
                "انتخاب ترک، زمان‌بندی و هم‌زمانی تغییر نمی‌کند.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun RecoveryHistoryCard(events: List<PlaybackRecoveryEvent>) {
    OsSectionCard(
        title = "تاریخچهٔ تلاش‌های بازیابی",
        icon = Icons.Outlined.TextFields
    ) {
        if (events.isEmpty()) {
            Text("تلاش بازیابی ثبت نشده است.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
        } else {
            events.takeLast(6).reversed().forEach { event ->
                Text(
                    "خطای ${OsBidiText.isolateLtr("${event.errorCode}")} • موقعیت ${OsBidiText.isolateLtr("${event.positionMs / 1000}")} ثانیه",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "این گزارش فقط کد خطا و موقعیت را نگه می‌دارد و مسیر یا URI رسانه را ذخیره نمی‌کند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PlayerBehaviorCard(
    behavior: PlayerBehaviorPreferences,
    profile: PlaybackProfile,
    onBehaviorChange: (PlayerBehaviorPreferences) -> Unit,
    onProfileChange: (PlaybackProfile) -> Unit
) {
    OsSectionCard(
        title = "تجربهٔ پخش",
        subtitle = "پروفایل، اندازهٔ کنترل‌ها و حرکت‌های صفحه",
        icon = Icons.Outlined.Speed
    ) {
        Text("پروفایل پخش", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            PlaybackProfile.entries.forEach { option ->
                OsFilterChip(
                    text = option.label,
                    selected = option == profile,
                    onClick = { onProfileChange(option) }
                )
            }
        }
        Text(
            profile.description,
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )

        Text("اندازهٔ کنترل‌ها", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OsPlayerControlScale.entries.forEach { scale ->
                OsFilterChip(
                    text = scale.label,
                    selected = scale == behavior.controlScale,
                    onClick = { onBehaviorChange(behavior.copy(controlScale = scale)) }
                )
            }
        }

        Text("حرکت‌های لمسی پخش", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            OsGestureMode.entries.forEach { mode ->
                OsFilterChip(
                    text = mode.label,
                    selected = mode == behavior.gestureMode,
                    onClick = { onBehaviorChange(behavior.copy(gestureMode = mode)) }
                )
            }
        }
        Text(
            behavior.gestureMode.description,
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )

        OsSettingRow(
            icon = Icons.Outlined.Settings,
            title = "حالت یک‌دستی",
            subtitle = "کنترل‌های اصلی بزرگ‌تر می‌شوند تا با یک دست راحت‌تر لمس شوند",
            trailing = {
                Switch(
                    checked = behavior.oneHandMode,
                    onCheckedChange = { onBehaviorChange(behavior.copy(oneHandMode = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = OsPalette.accent)
                )
            }
        )
        OsSettingRow(
            icon = Icons.Outlined.Settings,
            title = "پنهان‌شدن خودکار کنترل‌ها",
            subtitle = "کنترل‌ها بعد از چند ثانیه محو می‌شوند تا تصویر باز بماند",
            trailing = {
                Switch(
                    checked = behavior.autoHideControls,
                    onCheckedChange = { onBehaviorChange(behavior.copy(autoHideControls = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = OsPalette.accent)
                )
            }
        )
        if (behavior.autoHideControls) {
            Text(
                "مدت نمایش کنترل‌ها پس از آخرین لمس",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                PlayerBehaviorPreferences.autoHideDelayOptionsSeconds.forEach { seconds ->
                    OsFilterChip(
                        text = "${OsNumbers.count(seconds)} ثانیه",
                        selected = behavior.autoHideDelaySeconds == seconds,
                        onClick = { onBehaviorChange(behavior.copy(autoHideDelaySeconds = seconds)) }
                    )
                }
            }
            Text(
                "هر لمس دکمه یا سطح ویدیو، این زمان را از نو شروع می‌کند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        OsSettingRow(
            icon = Icons.Outlined.Settings,
            title = "روشن ماندن صفحه هنگام پخش",
            subtitle = "در حین پخش، صفحهٔ گوشی خاموش نمی‌شود",
            trailing = {
                Switch(
                    checked = behavior.keepScreenOn,
                    onCheckedChange = { onBehaviorChange(behavior.copy(keepScreenOn = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = OsPalette.accent)
                )
            }
        )
        Text(
            "اگر حرکت‌ها با دسترس‌پذیری یا عادت تو سازگار نیست، «بدون حرکت» را انتخاب کن؛ همهٔ کنترل‌ها با دکمه در دسترس می‌مانند.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
