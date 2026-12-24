package com.path.player.ui.studio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsSpacing
import com.path.player.studio.SmartCollection
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsDialogTone

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.BuildConfig
import com.path.player.core.model.MediaIdentity
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.data.library.SharedPreferencesLocalPlaylistStore
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import com.path.player.studio.BackupCodec
import com.path.player.studio.BackupHistoryEntry
import com.path.player.studio.BackupMerger
import com.path.player.studio.BackupPlaylist
import com.path.player.studio.BackupRestoreJournal
import com.path.player.studio.BackupSkippedRecord
import com.path.player.studio.BackupTranscript
import com.path.player.studio.LocalMediaMetadata
import com.path.player.studio.OsBackup
import com.path.player.studio.StudioStore
import com.path.player.studio.VideoTranscript
import com.path.player.ui.LibraryUiState
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Persian breakdown of skipped records, grouped by section. Counts use Persian digits and the
 * section labels are short, so the line stays readable inside RTL text.
 */
internal fun describeSkippedRecords(skipped: List<BackupSkippedRecord>): String =
    skipped.groupingBy { it.section }.eachCount()
        .entries.sortedBy { it.key.ordinal }
        .joinToString("، ") { (section, count) -> "${section.label} ${OsNumbers.count(count)}" }

@Composable
internal fun BackupScreen(
    state: LibraryUiState,
    metadata: Map<String, LocalMediaMetadata>,
    transcripts: Map<String, VideoTranscript>,
    settings: Map<String, String>,
    store: StudioStore,
    onChanged: () -> Unit,
    onRestored: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { SharedPreferencesMediaLibraryRepository(context) }
    val playlistStore = remember { SharedPreferencesLocalPlaylistStore(context) }
    val favoritesPreferences = remember {
        context.getSharedPreferences("os_library_favorites", Context.MODE_PRIVATE)
    }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<OsBackup?>(null) }
    var pendingSkipped by remember { mutableStateOf<List<BackupSkippedRecord>>(emptyList()) }
    var confirmReplace by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { writeTextToUri(context, uri, content) }
                    notice = "فایل پشتیبان ساخته شد. فایل‌های رسانه در آن کپی نشده‌اند."
                } catch (failure: Exception) {
                    error = failure.message ?: "ذخیرهٔ پشتیبان ناموفق بود."
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        notice = null
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readBoundedText(context, uri, 25 * 1024 * 1024) }
                // A malformed record is skipped and reported; the checksum, schema version
                // and section limits still reject the whole file.
                val report = withContext(Dispatchers.Default) { BackupCodec.decodeReporting(text) }
                pendingSkipped = report.skipped
                pendingImport = report.backup
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "فایل پشتیبان معتبر نیست."
            } finally {
                busy = false
            }
        }
    }

    fun favoritesJson(): String {
        val favorites = favoritesPreferences.getStringSet("uris", emptySet())
            ?.filterNot(MediaIdentity::isVault)
            ?.toList()
            .orEmpty()
        return JSONArray(favorites).toString()
    }

    fun sanitizeFavoritesSetting(settings: Map<String, String>): Map<String, String> {
        val raw = settings["favorites.uris"] ?: return settings
        val safe = runCatching { JSONArray(raw) }.getOrNull()
            ?.let { array ->
                (0 until array.length()).mapNotNull {
                    array.optString(it).takeIf(String::isNotBlank)
                }
            }
            ?.filterNot(MediaIdentity::isVault)
            ?: emptyList()
        return settings + ("favorites.uris" to JSONArray(safe).toString())
    }

    @Suppress("ApplySharedPref") // Restore/rollback must be durable, not queued behind process death.
    fun applyBackup(backup: OsBackup, replace: Boolean) {
        if (busy) return
        busy = true
        error = null
        notice = null
        scope.launch {
            var summary: String? = null
            var failureMessage: String? = null
            var rollbackFailure: String? = null
            var cancellation: CancellationException? = null
            withContext(Dispatchers.IO) {
                var rollback: (() -> Unit)? = null
                runCatching {
                    // Vault references stay inside the encrypted vault; never import them
                    // into unencrypted history, playlists, metadata or transcripts.
                    val safeBackup = backup.copy(
                        history = backup.history.filterNot { MediaIdentity.isVault(it.uri) },
                        playlists = backup.playlists.map { playlist ->
                            playlist.copy(
                                videoUris = playlist.videoUris.filterNot(MediaIdentity::isVault)
                            )
                        },
                        metadata = backup.metadata.filterNot { MediaIdentity.isVault(it.mediaUri) },
                        transcripts = backup.transcripts.filterNot { MediaIdentity.isVault(it.mediaUri) }
                    )
                    val importedHistory = safeBackup.history.map { it.toEntry() }
                    val importedPlaylists = safeBackup.playlists.map { it.toPlaylist() }
                    val importedMetadata = safeBackup.metadata
                    val importedTranscripts = safeBackup.transcripts.map { it.toTranscript() }
                    val importedCollections = safeBackup.collections
                    val currentHistory = repository.all()
                        .filterNot { MediaIdentity.isVault(it.uri) }
                    val currentPlaylists = playlistStore.all().map { playlist ->
                        playlist.copy(
                            videoUris = playlist.videoUris.filterNot(MediaIdentity::isVault)
                        )
                    }
                    val currentSettings = sanitizeFavoritesSetting(store.settings())
                    val currentMetadata = store.metadata()
                        .filterKeys { !MediaIdentity.isVault(it) }
                    val currentTranscripts = store.transcripts()
                        .filterKeys { !MediaIdentity.isVault(it) }
                    val currentCollections = store.userCollections()
                    val currentFavorites = favoritesPreferences.getStringSet("uris", emptySet())
                        .orEmpty()
                        .filterNot(MediaIdentity::isVault)
                        .toSet()
                    val journalBackup = OsBackup(
                        createdAtMs = System.currentTimeMillis(),
                        appVersion = BuildConfig.VERSION_NAME,
                        history = currentHistory.map(BackupHistoryEntry::from),
                        playlists = currentPlaylists.map(BackupPlaylist::from),
                        metadata = currentMetadata.values.toList(),
                        transcripts = currentTranscripts.values.map(BackupTranscript::from),
                        collections = currentCollections,
                        settings = currentSettings + (
                            "favorites.uris" to JSONArray(currentFavorites.toList()).toString()
                        )
                    )
                    BackupRestoreJournal.write(context, journalBackup)
                    rollback = {
                        repository.replaceAll(currentHistory)
                        playlistStore.replaceAll(currentPlaylists)
                        store.replaceMetadata(currentMetadata.values)
                        store.replaceTranscripts(currentTranscripts.values)
                        store.replaceUserCollections(currentCollections)
                        store.replaceSettings(currentSettings)
                        check(
                            favoritesPreferences.edit().putStringSet("uris", currentFavorites).commit()
                        ) { "بازگردانی علاقه‌مندی‌ها روی حافظه ذخیره نشد." }
                    }

                    val history = if (replace) importedHistory
                    else BackupMerger.mergeHistory(currentHistory, safeBackup.history)
                    repository.replaceAll(history)

                    val playlists = if (replace) importedPlaylists
                    else BackupMerger.mergePlaylists(currentPlaylists, safeBackup.playlists)
                    playlistStore.replaceAll(playlists)

                    val mergedMetadata = if (replace) importedMetadata.associateBy { it.mediaUri }
                    else BackupMerger.mergeMetadata(currentMetadata, importedMetadata)
                    store.replaceMetadata(mergedMetadata.values)

                    val mergedTranscripts = if (replace) importedTranscripts.associateBy { it.mediaUri }
                    else BackupMerger.mergeTranscripts(currentTranscripts, safeBackup.transcripts)
                    store.replaceTranscripts(mergedTranscripts.values)

                    val mergedCollections = if (replace) importedCollections
                    else currentCollections + importedCollections.filterNot { imported ->
                        currentCollections.any { it.id == imported.id }
                    }
                    store.replaceUserCollections(mergedCollections)

                    val mergedSettings = sanitizeFavoritesSetting(
                        if (replace) safeBackup.settings else currentSettings + safeBackup.settings
                    )
                    store.replaceSettings(mergedSettings)

                    val importedFavorites = safeBackup.settings["favorites.uris"]
                        ?.let { raw -> runCatching { JSONArray(raw) }.getOrNull() }
                        ?.let { array -> (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) } }
                        ?.filterNot(MediaIdentity::isVault)
                        ?: emptyList()
                    val favorites = if (replace) importedFavorites.toSet() else currentFavorites + importedFavorites
                    check(
                        favoritesPreferences.edit().putStringSet("uris", favorites).commit()
                    ) { "علاقه‌مندی‌ها روی حافظه ذخیره نشد." }

                    check(BackupRestoreJournal.clear(context)) {
                        "نشانگر بازیابی روی حافظه پاک نشد."
                    }
                    summary = "بازیابی انجام شد: ${OsNumbers.count(history.size)} تاریخچه، ${OsNumbers.count(playlists.size)} فهرست، ${OsNumbers.count(mergedMetadata.size)} فراداده، ${OsNumbers.count(mergedTranscripts.size)} زیرنویس." +
                        if (pendingSkipped.isEmpty()) {
                            ""
                        } else {
                            " ${OsNumbers.count(pendingSkipped.size)} رکورد نامعتبر نادیده گرفته شد."
                        }
                }.onFailure { failure ->
                    // Only report a rollback problem when the rollback itself threw.
                    val rollbackError = runCatching { rollback?.invoke() }.exceptionOrNull()
                    if (rollbackError == null) BackupRestoreJournal.clear(context)
                    rollbackFailure = rollbackError?.let { it.message ?: "خطای نامشخص" }
                    failureMessage = failure.message
                    if (failure is CancellationException) cancellation = failure
                }
            }
            busy = false
            cancellation?.let { throw it }
            val completed = summary
            if (completed != null) {
                notice = completed
                pendingImport = null
                pendingSkipped = emptyList()
                onChanged()
                onRestored()
            } else {
                error = if (rollbackFailure != null) {
                    "بازیابی ناموفق بود و بازگردانی خودکار نیز کامل نشد: " +
                        (rollbackFailure ?: "خطای نامشخص")
                } else {
                    failureMessage ?: "بازیابی ناموفق بود؛ داده‌های قبلی بازگردانده شد."
                }
            }
        }
    }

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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "پشتیبان و بازیابی", subtitle = "داده‌های محلی؛ بدون فایل رسانه، پیوست زیرنویس یا گنجینه", onBack = onBack) }
        item {
            StudioCard {
                Text("خروجی پشتیبان", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "تاریخچه، فهرست‌های پخش، فرادادهٔ کاربر، زیرنویس‌های ذخیره‌شده، مجموعه‌های شخصی، علاقه‌مندی‌ها و تنظیمات استودیو در یک فایل JSON ذخیره می‌شوند.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OsStatusPill("${OsNumbers.count(state.history.size)} تاریخچه")
                    OsStatusPill("${OsNumbers.count(state.playlists.size)} فهرست")
                    OsStatusPill("${OsNumbers.count(transcripts.size)} زیرنویس")
                }
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                val backup = OsBackup(
                                    createdAtMs = System.currentTimeMillis(),
                                    appVersion = BuildConfig.VERSION_NAME,
                                    history = state.history
                                        .filterNot { MediaIdentity.isVault(it.uri) }
                                        .map(BackupHistoryEntry::from),
                                    playlists = state.playlists.map { playlist ->
                                        BackupPlaylist.from(playlist).copy(
                                            videoUris = playlist.videoUris.filterNot(MediaIdentity::isVault)
                                        )
                                    },
                                    metadata = metadata.values
                                        .filterNot { MediaIdentity.isVault(it.mediaUri) },
                                    transcripts = transcripts.values
                                        .filterNot { MediaIdentity.isVault(it.mediaUri) }
                                        .map(BackupTranscript::from),
                                    collections = store.userCollections(),
                                    settings = settings + ("favorites.uris" to favoritesJson())
                                )
                                val encoded = withContext(Dispatchers.Default) { BackupCodec.encode(backup) }
                                pendingExport = encoded
                                exportLauncher.launch("os-backup-${System.currentTimeMillis()}.json")
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                error = failure.message
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                ) { Text("ساخت فایل پشتیبان") }
                Text(
                    "این فایل شامل مسیر/URI رسانه‌هاست، اما فایل‌های ویدیویی، فایل‌های پیوست زیرنویس (SRT/VTT) و فایل‌های گنجینهٔ خصوصی (Vault) را کپی نمی‌کند. زیرنویس‌های ذخیره‌شده در استودیو با متن و فرادادهٔ منبع/ترجمه پشتیبان می‌شوند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Text("بازیابی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "فایل پشتیبان قبلی را انتخاب کن. قبل از هر تغییری، خلاصه نمایش داده می‌شود و می‌توانی ادغام یا جایگزینی را انتخاب کنی.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "در حال خواندن…" else "انتخاب فایل پشتیبان") }
            }
        }
        pendingImport?.let { backup ->
            item {
                StudioCard {
                    Text("خلاصهٔ فایل پشتیبان", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "نسخهٔ ${backup.appVersion} • schema ${backup.schemaVersion}",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OsStatusPill("${OsNumbers.count(backup.history.size)} تاریخچه")
                        OsStatusPill("${OsNumbers.count(backup.playlists.size)} فهرست")
                        OsStatusPill("${OsNumbers.count(backup.metadata.size)} فراداده")
                    }
                    Text(
                        "${OsNumbers.count(backup.transcripts.size)} زیرنویس • ${OsNumbers.count(backup.collections.size)} مجموعه",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (pendingSkipped.isNotEmpty()) {
                        Text(
                            "رکوردهای ناخوانا نادیده گرفته می‌شوند: ${describeSkippedRecords(pendingSkipped)}. " +
                                "بقیهٔ رکوردهای سالم بازیابی می‌شوند.",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        Button(
                            onClick = { applyBackup(backup, replace = false) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                        ) { Text(if (busy) "در حال بازیابی…" else "ادغام") }
                        OutlinedButton(
                            onClick = { confirmReplace = true },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) { Text("جایگزینی", color = OsPalette.error) }
                    }
                    TextButton(onClick = { pendingImport = null; pendingSkipped = emptyList() }) { Text("انصراف") }
                }
            }
        }
        error?.let { message ->
            item { Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) }
        }
        notice?.let { message ->
            item { Text(message, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            Text(
                "بازیابی نسخه‌های قدیمی‌تر با schema 1 پشتیبانی می‌شود. داده‌های ناشناخته پیش از نوشتن رد می‌شوند؛ اگر نوشتن نیمه‌کاره شکست بخورد، برنامه تلاش می‌کند وضعیت قبلی را بازگرداند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (confirmReplace && pendingImport != null) {
        Aurora3Dialog(
            title = "جایگزینی کامل داده‌ها؟",
            message = "تاریخچه، فهرست‌ها، فراداده، زیرنویس‌ها، مجموعه‌ها، علاقه‌مندی‌ها و تنظیمات فعلی " +
                "با محتوای فایل پشتیبان جایگزین می‌شوند. این کار قابل بازگشت نیست.",
            tone = OsDialogTone.DESTRUCTIVE,
            confirmLabel = "جایگزین کن",
            onConfirm = {
                confirmReplace = false
                pendingImport?.let { applyBackup(it, replace = true) }
            },
            dismissLabel = "انصراف",
            onDismiss = { confirmReplace = false }
        )
    }
}
