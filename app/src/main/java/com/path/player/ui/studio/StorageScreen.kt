package com.path.player.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HealthAndSafety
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.DuplicateVerification
import com.path.player.studio.DuplicateVerifier
import com.path.player.studio.MediaFingerprintReader
import com.path.player.studio.MediaIntegrityChecker
import com.path.player.studio.MediaIntegrityResult
import com.path.player.studio.MediaIntegrityStatus
import com.path.player.studio.StorageAnalyzer
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StorageScreen(
    videos: List<LibraryVideo>,
    onPlay: (LibraryVideo) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overview = remember(videos) { StorageAnalyzer.overview(videos) }
    var verifying by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var verified by remember { mutableStateOf<List<DuplicateVerification>>(emptyList()) }
    var checking by remember { mutableStateOf(false) }
    var integrity by remember { mutableStateOf<List<MediaIntegrityResult>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "ابزار حافظه", subtitle = "فقط خواندن؛ هیچ فایلی حذف یا جابه‌جا نمی‌شود", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                OsStatusPill("${overview.totalVideos} ویدیو")
                OsStatusPill(OsNumbers.size(overview.totalBytes))
                OsStatusPill("${OsNumbers.count(overview.duplicateCandidates.size)} گروه هم‌حجم", positive = overview.duplicateCandidates.isEmpty())
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text("حجم پوشه‌ها", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                }
                if (overview.folders.isEmpty()) {
                    Text("پوشه‌ای شناسایی نشد.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    overview.folders.take(15).forEach { folder ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                folder.label,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${folder.videoCount} • ${OsNumbers.size(folder.totalBytes)}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text("نامزدهای فایل تکراری", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "گروه‌بندی اولیه فقط بر اساس حجم است. برای تأیید، اثر انگشت محتوای ابتدا و انتهای فایل محاسبه می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (overview.duplicateCandidates.isEmpty()) {
                    Text("گروه هم‌حجمی پیدا نشد.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    overview.duplicateCandidates.take(8).forEach { group ->
                        Text(
                            "${OsNumbers.size(group.sizeBytes)} • ${OsNumbers.count(group.videos.size)} فایل",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        group.videos.take(4).forEach { video ->
                            Text(
                                "• ${video.displayName}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        verifying = true
                        error = null
                        verified = emptyList()
                        scope.launch {
                            try {
                                val groups = overview.duplicateCandidates
                                val results = withContext(Dispatchers.IO) {
                                    val map = HashMap<String, String?>()
                                    DuplicateVerifier.verify(groups) { video ->
                                        map.getOrPut(video.uri) {
                                            MediaFingerprintReader.fingerprint(context, video)
                                        }
                                    }
                                }
                                verified = results
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                error = failure.message ?: "محاسبهٔ اثر انگشت ناموفق بود."
                            } finally {
                                verifying = false
                            }
                        }
                    },
                    enabled = !verifying && overview.duplicateCandidates.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                ) { Text(if (verifying) "در حال بررسی محتوا…" else "تأیید محتوای تکراری") }
                if (verified.isNotEmpty()) {
                    Text("${OsNumbers.count(verified.size)} گروه با محتوای یکسان تأیید شد.", color = OsPalette.success, style = MaterialTheme.typography.bodySmall)
                    verified.take(10).forEach { group ->
                        Text(
                            "${OsNumbers.size(group.sizeBytes)} • ${OsNumbers.count(group.videos.size)} فایل یکسان",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else if (!verifying && overview.duplicateCandidates.isNotEmpty()) {
                    Text("هنوز اثر انگشت محاسبه نشده است.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.HealthAndSafety, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text("بررسی سلامت فایل‌ها", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "۵۰ فایل اول با MediaExtractor بررسی می‌شوند. فایل ناخوانا یا بدون ترک گزارش می‌شود؛ هیچ تغییری اعمال نمی‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = {
                        checking = true
                        error = null
                        integrity = emptyList()
                        progress = null
                        scope.launch {
                            try {
                                val sample = videos.take(50)
                                val results = ArrayList<MediaIntegrityResult>()
                                withContext(Dispatchers.IO) {
                                    sample.forEachIndexed { index, video ->
                                        results += MediaIntegrityChecker.inspect(context, video)
                                        if (index % 10 == 0) {
                                            progress = "بررسی ${OsNumbers.count(index + 1)} از ${OsNumbers.count(sample.size)}"
                                        }
                                    }
                                }
                                integrity = results
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                error = failure.message ?: "بررسی سلامت ناموفق بود."
                            } finally {
                                checking = false
                                progress = null
                            }
                        }
                    },
                    enabled = !checking && videos.isNotEmpty()
                ) { Text(if (checking) "در حال بررسی…" else "بررسی ۵۰ فایل اول") }
                progress?.let { Text(it, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall) }
                if (integrity.isNotEmpty()) {
                    val unreadable = integrity.count { it.status == MediaIntegrityStatus.UNREADABLE }
                    val noTracks = integrity.count { it.status == MediaIntegrityStatus.NO_TRACKS }
                    Text(
                        "${OsNumbers.count(integrity.size)} فایل بررسی شد • ${OsNumbers.count(unreadable)} ناخوانا • ${OsNumbers.count(noTracks)} بدون ترک",
                        color = if (unreadable + noTracks == 0) OsPalette.success else OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    integrity.filter { it.status != MediaIntegrityStatus.READABLE }.take(12).forEach { result ->
                        val video = videos.firstOrNull { it.uri == result.mediaUri }
                        Text(
                            "• ${video?.displayName ?: result.mediaUri.takeLast(40)} — ${result.status.name}${result.detail?.let { " • $it" } ?: ""}",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (overview.largeVideos.isNotEmpty()) {
            item {
                StudioCard {
                    Text("فایل‌های حجیم (بیش از ۱ گیگابایت)", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    overview.largeVideos.take(10).forEach { video ->
                        Row(Modifier.fillMaxWidth().padding(vertical = OsSpacing.xxs), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                video.displayName,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                OsNumbers.size(video.sizeBytes),
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
        error?.let { message ->
            item { Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            Text(
                "هیچ عملیات حذف، انتقال یا بازنویسی در این صفحه وجود ندارد. تصمیم نهایی دربارهٔ فایل‌ها با کاربر است.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
