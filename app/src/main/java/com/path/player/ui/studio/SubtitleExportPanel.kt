package com.path.player.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.SubtitleStudioEditor
import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The single subtitle export surface, shared by the subtitle editor and the workspace.
 *
 * It only serialises the cues it is given; it never shifts timing. Bilingual composition is
 * produced by [com.path.player.services.OsSubtitleTranslationPanel] through
 * [com.path.player.subtitles.BilingualSubtitleComposer] and is not duplicated here.
 */
@Composable
internal fun SubtitleExportPanel(
    video: LibraryVideo?,
    cues: List<SubtitleCue>,
    canExport: Boolean,
    onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    onNotice: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val validation = remember(cues) { SubtitleStudioEditor.validate(cues) }
    val enabled = canExport && validation.isValid && cues.isNotEmpty()
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val srtExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { writeTextToUri(context, uri, content) }
                    onNotice("فایل SRT ذخیره شد.")
                } catch (failure: Exception) {
                    onError(failure.message ?: "ذخیرهٔ SRT ناموفق بود.")
                }
            }
        }
    }
    val vttExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { writeTextToUri(context, uri, content) }
                    onNotice("فایل VTT ذخیره شد.")
                } catch (failure: Exception) {
                    onError(failure.message ?: "ذخیرهٔ VTT ناموفق بود.")
                }
            }
        }
    }

    StudioCard {
        Text("خروجی و اتصال", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Button(
                onClick = {
                    runCatching { SubtitleStudioEditor.exportSrt(cues) }
                        .onSuccess {
                            pendingExport = it
                            srtExportLauncher.launch("os-subtitle.srt")
                        }
                        .onFailure { onError(it.message ?: "ساخت SRT ناموفق بود.") }
                },
                enabled = enabled,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OsPalette.accent,
                    contentColor = OsPalette.onAccent
                )
            ) { Text("ذخیره SRT") }
            OutlinedButton(
                onClick = {
                    runCatching { SubtitleStudioEditor.exportVtt(cues) }
                        .onSuccess {
                            pendingExport = it
                            vttExportLauncher.launch("os-subtitle.vtt")
                        }
                        .onFailure { onError(it.message ?: "ساخت VTT ناموفق بود.") }
                },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) { Text("ذخیره VTT") }
        }
        OutlinedButton(
            onClick = {
                val target = video ?: return@OutlinedButton
                runCatching { SubtitleStudioEditor.exportSrt(cues) }
                    .onSuccess { text ->
                        scope.launch {
                            onAttachSubtitle(
                                target.uri,
                                "os-studio-subtitle.srt",
                                text.toByteArray(Charsets.UTF_8)
                            ).onSuccess {
                                onNotice(
                                    "زیرنویس برای همین ویدیو ذخیره شد و هنگام پخش خودکار نمایش داده می‌شود."
                                )
                            }.onFailure {
                                onError(it.message ?: "ذخیرهٔ زیرنویس ناموفق بود.")
                            }
                        }
                    }
                    .onFailure { onError(it.message ?: "ساخت SRT ناموفق بود.") }
            },
            enabled = enabled && video != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(6.dp))
            Text("ذخیره و اتصال به همین ویدیو", color = OsPalette.textPrimary)
        }
        Text(
            "ویرایش‌های بالا فقط متن ذخیره‌شده در استودیو را تغییر می‌دهند و روی پخش جاری اثر ندارند. " +
                "با «ذخیره و اتصال»، فایل در حافظهٔ خصوصی برنامه ذخیره و به همین هویت رسانه (URI) گره می‌خورد؛ " +
                "پس از بازکردن دوبارهٔ برنامه هم خودکار پیدا می‌شود. فایل اصلی رسانه تغییر نمی‌کند. " +
                "این بخش زمان‌بندی را تغییر نمی‌دهد.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
