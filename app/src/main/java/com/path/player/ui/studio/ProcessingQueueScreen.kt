package com.path.player.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.asr.TranscriptionPhase
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.VoskRuntime
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.formatFileSize

/**
 * Truthful processing view: it reflects the real foreground transcription service and the
 * real installed model set. It never shows invented queue items.
 */
@Composable
internal fun ProcessingQueueScreen(
    onBack: () -> Unit,
    onOpenModelCenter: () -> Unit
) {
    val context = LocalContext.current
    val modelStore = remember(context) { LocalModelPackageStore(context) }
    // Re-read on recomposition so an install completed while this screen was
    // alive is not shown as missing.
    val models = modelStore.installed()
    val state by TranscriptionService.state.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "صف پردازش", subtitle = "وضعیت زندهٔ رونویسی آفلاین و مدل‌های نصب‌شده", onBack = onBack) }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Queue, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        "رونویسی در حال اجرا",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    OsStatusPill(
                        text = when (state) {
                            is TranscriptionUiState.Running -> "در حال اجرا"
                            is TranscriptionUiState.Completed -> "پایان‌یافته"
                            is TranscriptionUiState.Failed -> "ناموفق"
                            is TranscriptionUiState.Cancelled -> "لغو‌شده"
                            is TranscriptionUiState.Paused -> "متوقف"
                            TranscriptionUiState.Idle -> "بی‌کار"
                        },
                        positive = state is TranscriptionUiState.Running ||
                            state is TranscriptionUiState.Completed ||
                            state is TranscriptionUiState.Paused
                    )
                }
                when (val value = state) {
                    is TranscriptionUiState.Running -> {
                        val percent = (value.progress * 100f).toInt().coerceIn(0, 100)
                        Text(
                            "${OsNumbers.percent(percent)} • ${OsNumbers.count(value.words)} کلمه • مدل ${value.modelId}",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OsProgressBar(fraction = value.progress)
                        OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                            Text("لغو رونویسی", color = OsPalette.error)
                        }
                    }
                    is TranscriptionUiState.Completed -> {
                        Text(
                            "زیرنویس برای ویدیوی انتخاب‌شده ذخیره شد: ${value.cueCount} دیالوگ.",
                            color = OsPalette.success,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = { TranscriptionService.resetState() }) {
                            Text("پاک‌کردن وضعیت")
                        }
                    }
                    is TranscriptionUiState.Paused -> {
                        Text(
                            if (value.phase == TranscriptionPhase.TRANSCRIBING) {
                                "کار متوقف شد؛ اگر پیشرفت ذخیره شده باشد، ادامه از همان‌جا پی گرفته می‌شود."
                            } else {
                                "کار متوقف شد؛ برای این مرحله پیشرفت ذخیره نشده و ادامه از ابتدا اجرا می‌شود."
                            },
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = { TranscriptionService.resetState() }) {
                            Text("پاک‌کردن وضعیت")
                        }
                    }
                    is TranscriptionUiState.Failed -> {
                        Text(value.message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { TranscriptionService.resetState() }) {
                            Text("پاک‌کردن وضعیت")
                        }
                    }
                    is TranscriptionUiState.Cancelled -> {
                        Text(
                            value.message ?: "رونویسی لغو شد؛ نقطهٔ پیشرفت ذخیره شده و از Subtitle Studio قابل ادامه است.",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = { TranscriptionService.resetState() }) {
                            Text("پاک‌کردن وضعیت")
                        }
                    }
                    TranscriptionUiState.Idle -> {
                        Text(
                            "هیچ رونویسی فعالی نیست. برای ساخت زیرنویس خودکار به Subtitle Studio برو.",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            StudioCard {
                Text(
                    "مدل‌های نصب‌شده",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "موتور بومی Vosk: ${if (VoskRuntime.isAvailable()) "در دسترس" else "بارگذاری نشد"} • " +
                        "مصرف: ${formatFileSize(modelStore.totalBytes())}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                val vosk = models.filter { it.format == LocalModelFormat.VOSK_DIRECTORY }
                if (vosk.isEmpty()) {
                    StudioEmpty("هیچ مدل گفتار به متنی نصب نشده است.")
                    OutlinedButton(onClick = onOpenModelCenter, modifier = Modifier.fillMaxWidth()) {
                        Text("رفتن به AI Model Center", color = OsPalette.accent)
                    }
                } else {
                    vosk.forEach { model ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(model.displayName, color = OsPalette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${model.languageTag ?: "زبان نامشخص"} • ${OsNumbers.size(model.sizeBytes)}",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            OsStatusPill("آماده", positive = true)
                        }
                    }
                }
            }
        }
    }
}
