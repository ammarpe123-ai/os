package com.path.player.ui.studio

import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsSpacing
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsDialogTone

import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.LifecycleEventObserver
import com.path.player.core.io.CacheLeaseRegistry
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsSecureWindow
import com.path.player.designsystem.OsWindowPrivacy
import com.path.player.security.lock.AppLockScope
import com.path.player.security.lock.AppLockSettings
import com.path.player.security.vault.VaultExportOutcome
import com.path.player.security.vault.VaultExportStaging
import com.path.player.security.vault.VaultItem
import com.path.player.security.vault.VaultRepository
import java.io.File
import com.path.player.ui.AppLockScreen
import com.path.player.ui.components.OsPrimaryButton
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Real encrypted vault. Import copies the selected file into an AES-256-GCM container;
 * playback goes through `osvault://` and never writes plaintext to disk.
 */
/** Rotation keeps an unlocked vault screen; a restored process must re-authenticate. */
private object VaultSession {
    val id: String = java.util.UUID.randomUUID().toString()
}

private val VaultUnlockedSaver = listSaver<Boolean, Any>(
    save = { listOf(it, VaultSession.id) },
    restore = { saved ->
        if (saved.getOrNull(1) == VaultSession.id) saved[0] as? Boolean else null
    }
)

@Composable
internal fun VaultScreen(
    onPlayVault: (VaultItem) -> Unit,
    onBack: () -> Unit,
    vaultLock: AppLockSettings = AppLockSettings.DEFAULT
) {
    val context = LocalContext.current
    // The vault listing, its metadata and the decrypted thumbnails must never reach a
    // screenshot, a screen recording or a cast. Scoped to this screen and reversible on dispose.
    OsSecureWindow(enabled = OsWindowPrivacy.shouldSecure(
        vaultSurfaceVisible = true,
        pairingSecretVisible = false,
        vaultMediaActive = false
    ))
    var vaultUnlocked by rememberSaveable(stateSaver = VaultUnlockedSaver) {
        mutableStateOf(vaultLock.scope != AppLockScope.VAULT_ONLY)
    }
    // Enabling vault locking while this screen is already open must gate it immediately, but
    // the initial launch must not overwrite a value restored across a rotation.
    var lastScope by remember { mutableStateOf(vaultLock.scope) }
    LaunchedEffect(vaultLock.scope) {
        if (vaultLock.scope != lastScope) {
            lastScope = vaultLock.scope
            vaultUnlocked = vaultLock.scope != AppLockScope.VAULT_ONLY
        }
    }
    val activity = context as? ComponentActivity
    DisposableEffect(activity, vaultLock.scope) {
        if (activity == null || vaultLock.scope != AppLockScope.VAULT_ONLY) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                // A rotation is not the user leaving; re-locking there would demand the device
                // credential again on every orientation change.
                if (event == Lifecycle.Event.ON_STOP && !activity.isChangingConfigurations) {
                    vaultUnlocked = false
                }
            }
            activity.lifecycle.addObserver(observer)
            onDispose { activity.lifecycle.removeObserver(observer) }
        }
    }
    if (vaultLock.scope == AppLockScope.VAULT_ONLY && !vaultUnlocked) {
        AppLockScreen(
            title = "گنجینهٔ خصوصی قفل است",
            subtitle = "برای دیدن فایل‌های رمزنگاری‌شده، قفل صفحهٔ دستگاه را تأیید کن.",
            onUnlocked = { vaultUnlocked = true },
            onBack = onBack
        )
        return
    }
    val repository = remember(context) { VaultRepository.create(context) }
    val scope = rememberCoroutineScope()
    var available by remember { mutableStateOf<Boolean?>(null) }
    var items by remember { mutableStateOf(emptyList<VaultItem>()) }
    var message by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultItem?>(null) }
    var pendingExport by remember { mutableStateOf<VaultItem?>(null) }
    var pendingCleanup by remember { mutableStateOf(0) }

    suspend fun refresh() {
        val listed = withContext(Dispatchers.IO) { runCatching { repository.list() } }
        items = listed.getOrDefault(emptyList())
        listed.exceptionOrNull()?.let { message = "فهرست گنجینه خوانده نشد: ${it.message ?: "خطای نامشخص"}" }
        pendingCleanup = withContext(Dispatchers.IO) { repository.pendingCleanupCount() }
        if (available == null) {
            available = withContext(Dispatchers.IO) { repository.isAvailable() }
        }
    }
    androidx.compose.runtime.LaunchedEffect(repository) {
        // Reclaim decrypted staging left by a crashed export before listing.
        withContext(Dispatchers.IO) {
            VaultExportStaging.purgeStale(context.cacheDir, CacheLeaseRegistry.activePaths())
        }
        refresh()
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = null
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val name = context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "ویدیو"
                    val mime = context.contentResolver.getType(uri)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        repository.import(input, name, mime)
                    } ?: throw IllegalStateException("فایل انتخاب‌شده قابل خواندن نیست.")
                }
            }
            result.onSuccess {
                available = true
                refresh()
                message = "«${it.displayName}» رمزنگاری و به گنجینه اضافه شد."
            }.onFailure {
                message = "افزودن ناموفق بود: ${it.message ?: "خطای نامشخص"}"
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/*")) { uri ->
        val item = pendingExport
        pendingExport = null
        if (uri == null || item == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    // Decrypt into app-private staging first. A vault failure must not truncate
                    // or delete a document the user may have selected for the export.
                    val staged = File.createTempFile("vault-export-", ".bin", context.cacheDir)
                    CacheLeaseRegistry.acquire(staged)
                    try {
                        // Every chunk authenticates before the first plaintext byte, so a
                        // corrupt container cannot reach the destination document.
                        val outcome = staged.outputStream().use { output ->
                            repository.exportChecked(item.id, output)
                        }
                        if (outcome != VaultExportOutcome.EXPORTED) {
                            return@withContext outcome
                        }
                        val written = context.contentResolver.openOutputStream(uri)?.use { output ->
                            staged.inputStream().use { input -> input.copyTo(output) }
                            true
                        } ?: false
                        if (written) VaultExportOutcome.EXPORTED else VaultExportOutcome.IO_FAILED
                    } finally {
                        CacheLeaseRegistry.release(staged)
                        staged.delete()
                    }
                }
            }
            message = when (result.getOrElse { VaultExportOutcome.IO_FAILED }) {
                VaultExportOutcome.EXPORTED ->
                    "«${item.displayName}» رمزگشایی و ذخیره شد."
                VaultExportOutcome.NOT_FOUND ->
                    "این فایل در گنجینه پیدا نشد یا دادهٔ رمزنگاری‌شدهٔ آن حذف شده است."
                VaultExportOutcome.UNAVAILABLE ->
                    "کلید Keystore روی این دستگاه در دسترس نیست؛ خروجی گرفتن ممکن نیست."
                VaultExportOutcome.INTEGRITY_FAILED ->
                    "دادهٔ رمزنگاری‌شده یکپارچه نیست (آسیب یا دست‌کاری). به‌دلیل امنیت، " +
                        "هیچ بایتی از خروجی نوشته نشد."
                VaultExportOutcome.IO_FAILED ->
                    "خروجی گرفتن نیمه‌کاره ماند؛ فایل مقصد کامل نیست. دوباره تلاش کن."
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
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_STUDIO,
                title = "گنجینهٔ خصوصی",
                subtitle = "رمزنگاری واقعی AES-256-GCM با کلید Android Keystore",
                onBack = onBack
            )
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        when (available) {
                            null -> "در حال بررسی کلید Keystore…"
                            true -> "کلید امن در Keystore آماده است"
                            false -> "Keystore روی این دستگاه در دسترس نیست"
                        },
                        color = if (available == false) OsPalette.error else OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    "فایل‌ها فقط روی همین دستگاه رمزنگاری می‌شوند و هیچ‌گاه بدون تأیید تو به سروری فرستاده نمی‌شوند. " +
                        "اگر کلید Keystore از بین برود (مثلاً بازنشانی کارخانه)، بازیابی ممکن نیست.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                if (message != null) {
                    Text(message!!, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
                }
                OsPrimaryButton(
                    text = "افزودن ویدیو به گنجینه",
                    onClick = { importer.launch(arrayOf("video/*")) },
                    enabled = available == true,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Add
                )
            }
        }

        if (pendingCleanup > 0) {
            item {
                StudioCard {
                    Text(
                        "پاک‌سازی ${OsNumbers.count(pendingCleanup)} فایل رمزنگاری‌شدهٔ حذف‌شده کامل نشد. " +
                            "فایل از فهرست حذف شده اما فضای دیسک هنوز آزاد نشده است.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OsPrimaryButton(
                        text = "تلاش دوباره برای پاک‌سازی",
                        onClick = {
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) { repository.cleanupOrphans() }
                                }
                                refresh()
                                message = result.fold(
                                    onSuccess = { "پاک‌سازی دوباره انجام شد." },
                                    onFailure = {
                                        "پاک‌سازی کامل نشد: ${it.message ?: "خطای نامشخص"}. فایل‌ها از فهرست حذف شده‌اند."
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item { StudioEmpty("هنوز فایلی در گنجینه نیست. با دکمهٔ بالا یک ویدیو را رمزنگاری کن.") }
        } else {
            item {
                Text(
                    "${OsNumbers.count(items.size)} فایل • ${formatBytes(repository.totalCiphertextBytes())} روی حافظه",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            items(items, key = { it.id }) { item ->
                OsSpatialSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    depth = OsDepth.RAISED,
                    color = OsPalette.card
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(OsSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)
                  ) {
                    Text(
                        item.displayName,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        OsBidiText.metadata(
                            formatBytes(item.plaintextSizeBytes),
                            formatDate(item.createdAtEpochMillis),
                            item.mimeType
                        ),
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OutlinedButton(
                            onClick = { onPlayVault(item) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = OsPalette.accent)
                            Spacer(Modifier.width(OsSpacing.xs))
                            Text("پخش")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val healthy = withContext(Dispatchers.IO) { repository.verify(item.id) }
                                    message = if (healthy) {
                                        "یکپارچگی «${item.displayName}» تأیید شد."
                                    } else {
                                        "یکپارچگی «${item.displayName}» تأیید نشد."
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Verified, contentDescription = "بررسی یکپارچگی", tint = OsPalette.accent)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingExport = item
                                exporter.launch(item.displayName)
                            }
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = "خروجی رمزگشایی‌شده", tint = OsPalette.textSecondary)
                        }
                        OutlinedButton(onClick = { deleteTarget = item }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف از گنجینه", tint = OsPalette.error)
                        }
                    }
                  }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        Aurora3Dialog(
            title = "حذف از گنجینه",
            message = "«${target.displayName}» برای همیشه حذف می‌شود. این کار برگشت‌پذیر نیست.",
            tone = OsDialogTone.DESTRUCTIVE,
            confirmLabel = "حذف",
            onConfirm = {
                scope.launch {
                    val deleted = withContext(Dispatchers.IO) {
                        runCatching { repository.delete(target.id) }.getOrDefault(false)
                    }
                    deleteTarget = null
                    refresh()
                    message = if (deleted) {
                        "فایل حذف شد."
                    } else {
                        "حذف کامل نشد؛ وضعیت فهرست و پاک‌سازی دیسک را بررسی کن."
                    }
                }
            },
            dismissLabel = "انصراف",
            onDismiss = { deleteTarget = null }
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "${OsNumbers.count(bytes)} بایت"
    val kb = bytes / 1024.0
    if (kb < 1024) return OsNumbers.count(kb.toLong()) + " کیلوبایت"
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(java.util.Locale.US, "%.1f", mb).let { OsNumbers.count(it) } + " مگابایت"
    return String.format(java.util.Locale.US, "%.2f", mb / 1024.0).let { OsNumbers.count(it) } + " گیگابایت"
}

private fun formatDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.forLanguageTag("fa-IR")))
