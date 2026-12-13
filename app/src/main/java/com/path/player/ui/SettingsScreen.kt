package com.path.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.path.player.BuildConfig
import com.path.player.DeviceCodecInventoryPanel
import com.path.player.PlaybackRecoveryEvent
import com.path.player.SubtitleAppearance
import com.path.player.SubtitleTextColor
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.services.OnlineSubtitleSearchPanel
import com.path.player.services.OsSpeechRecognitionPanel
import com.path.player.services.OsSubtitleTranslationPanel
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill

@Composable
internal fun SettingsScreen(
    state: LibraryUiState,
    player: PlayerUiState,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onOrientation: (PlayerOrientationMode) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onOpenHistory: () -> Unit,
    onDownloadSubtitle: (String, ByteArray) -> Unit,
    onSaveTranslatedSubtitle: (String, ByteArray) -> Unit,
    onSaveTranscript: (String, ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    var onlineExpanded by remember { mutableStateOf(false) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                title = "تنظیمات",
                subtitle = "تجربهٔ پخش، کتابخانه و حریم خصوصی"
            )
        }

        item { OsSectionHeader("ظاهر زیرنویس", "APPEARANCE") }
        item {
            SubtitleAppearanceSettings(
                appearance = player.subtitleAppearance,
                onChange = onSubtitleAppearance,
                onReset = { onSubtitleAppearance(SubtitleAppearance.DEFAULT) }
            )
        }

        item { OsSectionHeader("جهت صفحه در پخش تمام‌صفحه", "PLAYER") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "این تنظیم فقط وقتی وارد پخش تمام‌صفحه می‌شوی اعمال می‌شود.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        PlayerOrientationMode.entries.forEach { mode ->
                            FilterChip(
                                selected = player.orientationMode == mode,
                                onClick = { onOrientation(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OsPalette.accentContainer,
                                    selectedLabelColor = OsPalette.accent,
                                    labelColor = OsPalette.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        }

        item { OsSectionHeader("کتابخانه و حافظه", "LIBRARY") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text("اسکن رسانهٔ دستگاه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${state.videos.size} ویدیو در فهرست • ${state.favorites.size} علاقه‌مندی",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OsStatusPill(
                            text = if (state.deviceAccessGranted) "فعال" else "بدون اجازه",
                            positive = state.deviceAccessGranted
                        )
                    }
                    Button(
                        onClick = onScanDevice,
                        enabled = !state.isDeviceScanning,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.background)
                    ) { Text(if (state.isDeviceScanning) "در حال اسکن…" else "اسکن دوبارهٔ دستگاه") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onChooseFolder, modifier = Modifier.weight(1f)) {
                            Text(if (state.folderSelected) "تغییر پوشه" else "انتخاب پوشه")
                        }
                        if (state.folderSelected) {
                            OutlinedButton(onClick = onRescanFolder, enabled = !state.isFolderScanning) {
                                Text(if (state.isFolderScanning) "در حال اسکن" else "بازخوانی")
                            }
                        }
                    }
                    if (state.folderSelected) {
                        TextButton(onClick = onClearFolder) { Text("حذف پوشه از OS", color = OsPalette.error) }
                    }
                    if (state.deviceErrorMessage != null) OsErrorCard(state.deviceErrorMessage)
                    if (state.folderErrorMessage != null) OsErrorCard(state.folderErrorMessage)
                }
            }
        }

        item {
            TextButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = OsPalette.accent)
                Spacer(Modifier.width(7.dp))
                Text("بازکردن تاریخچهٔ کامل تماشا", color = OsPalette.accent)
            }
        }

        item {
            ExpandableHeader(
                icon = Icons.Outlined.Cloud,
                title = "ابزارهای آنلاین",
                subtitle = "جست‌وجوی زیرنویس، ترجمه و تبدیل گفتار به زیرنویس",
                expanded = onlineExpanded,
                onToggle = { onlineExpanded = !onlineExpanded }
            )
        }
        item {
            AnimatedVisibility(visible = onlineExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OsPalette.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
                    ) {
                        Text(
                            "این ابزارها آفلاین کار نمی‌کنند و به یک سرور HTTPS سازگار با OS نیاز دارند. کلید سرویس‌دهنده هرگز در برنامه ذخیره نمی‌شود.",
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
            }
        }

        item {
            ExpandableHeader(
                icon = Icons.Outlined.Settings,
                title = "تشخیص و گزارش‌ها",
                subtitle = "توانایی رمزگشای دستگاه و تلاش‌های بازیابی پخش",
                expanded = diagnosticsExpanded,
                onToggle = { diagnosticsExpanded = !diagnosticsExpanded }
            )
        }
        item {
            AnimatedVisibility(visible = diagnosticsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DeviceCodecInventoryPanel()
                    RecoveryHistoryCard(player.recoveryEvents)
                }
            }
        }

        item { OsSectionHeader("دربارهٔ OS", "ABOUT") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("OS Media Player", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("نسخهٔ ${BuildConfig.VERSION_NAME} • بستهٔ ${BuildConfig.APPLICATION_ID}", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "پخش‌کنندهٔ آفلاین‌محور اندروید. کتابخانه، تاریخچه، علاقه‌مندی‌ها و فهرست‌های پخش روی همین دستگاه نگه‌داری می‌شوند.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OsStatusPill("Offline first", icon = Icons.Outlined.Info)
                        OsStatusPill("بدون تبلیغ", icon = Icons.Outlined.AutoAwesome)
                    }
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

@Composable
private fun ExpandableHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = OsPalette.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OsPalette.accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onToggle) {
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.accent)
                Spacer(Modifier.width(8.dp))
                Text("زیرنویس", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onReset) { Text("بازنشانی", color = OsPalette.accent) }
            }
            Text("اندازهٔ نوشته: ${(appearance.fontScale * 100).toInt()}٪", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
            Slider(
                value = appearance.fontScale,
                onValueChange = { onChange(appearance.copy(fontScale = it)) },
                valueRange = 0.75f..1.50f
            )
            Text("رنگ نوشته", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SubtitleTextColor.entries.forEach { color ->
                    FilterChip(
                        selected = appearance.textColor == color,
                        onClick = { onChange(appearance.copy(textColor = color)) },
                        label = { Text(color.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OsPalette.accentContainer,
                            selectedLabelColor = OsPalette.accent,
                            labelColor = OsPalette.textSecondary
                        )
                    )
                }
            }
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
                "این تنظیمات روی زیرنویس‌های تعبیه‌شده و فایل‌های SRT/VTT اعمال می‌شود.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun RecoveryHistoryCard(events: List<PlaybackRecoveryEvent>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("تاریخچهٔ تلاش‌های بازیابی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
            if (events.isEmpty()) {
                Text("تلاش بازیابی ثبت نشده است.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                events.takeLast(6).reversed().forEach { event ->
                    Text(
                        "خطای ${event.errorCode} • موقعیت ${event.positionMs / 1000} ثانیه",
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
}
