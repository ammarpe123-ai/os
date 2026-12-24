package com.path.player.ui.studio

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsSpacing
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsDialogTone

import android.app.ActivityManager
import android.content.Context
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.path.player.core.io.CacheCleanupPolicy
import com.path.player.core.io.CacheLeaseRegistry
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.studio.StorageAnalyzer
import com.path.player.ui.LibraryUiState
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun HealthScreen(
    context: Context,
    state: LibraryUiState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var studioBytes by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val activityManager = remember {
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    }
    val memoryInfo = remember {
        ActivityManager.MemoryInfo().also { info -> activityManager?.getMemoryInfo(info) }
    }
    val runtime = remember { Runtime.getRuntime() }

    fun refreshSizes() {
        scope.launch {
            val sizes = withContext(Dispatchers.IO) {
                directorySize(context.cacheDir) to directorySize(File(context.filesDir, "studio"))
            }
            cacheBytes = sizes.first
            studioBytes = sizes.second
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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "سلامت دستگاه", subtitle = "تشخیص حافظه، کش و وضعیت کتابخانه", onBack = onBack) }
        item {
            StudioCard {
                Text("حافظهٔ دستگاه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OsStatusPill(
                        "RAM آزاد: ${OsNumbers.size(memoryInfo.availMem)}",
                        positive = !memoryInfo.lowMemory
                    )
                    OsStatusPill(
                        "کل: ${OsNumbers.size(memoryInfo.totalMem)}"
                    )
                }
                if (memoryInfo.lowMemory) {
                    Text(
                        "سیستم اعلام کرده حافظه کم است. پخش و تحلیل هم‌زمان ممکن است کند شود.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "JVM: ${OsNumbers.size(runtime.totalMemory() - runtime.freeMemory())} استفاده‌شده از ${OsNumbers.size(runtime.maxMemory())}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Text("کش و دادهٔ استودیو", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "کش برنامه: ${cacheBytes?.let(StorageAnalyzer::formatBytes) ?: "در حال محاسبه…"}",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "دادهٔ استودیو (زیرنویس/فراداده): ${studioBytes?.let(StorageAnalyzer::formatBytes) ?: "در حال محاسبه…"}",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OutlinedButton(onClick = { refreshSizes() }) { Text("به‌روزرسانی") }
                    Button(
                        onClick = { confirmClear = true },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = OsPalette.surfaceRaised, contentColor = OsPalette.textPrimary)
                    ) { Text("پاک‌کردن کش") }
                }
                Text(
                    "پاک‌کردن کش، زیرنویس‌های ذخیره‌شده در حافظهٔ دائمی، تاریخچه، فهرست‌ها و فراداده را حذف نمی‌کند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Text("کتابخانه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OsStatusPill("${OsNumbers.count(state.videos.size)} ویدیو")
                    OsStatusPill("${OsNumbers.count(state.history.size)} تاریخچه")
                    OsStatusPill("${OsNumbers.count(state.favorites.size)} علاقه‌مندی")
                }
                Text(
                    "کل حجم نمایه‌شده: ${OsNumbers.size(state.videos.sumOf { it.sizeBytes })}",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "دسترسی دستگاه: ${if (state.deviceAccessGranted) "فعال" else "بدون اجازه"} • پوشه: ${if (state.folderSelected) "انتخاب‌شده" else "انتخاب نشده"}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Text("ایمنی وضعیت", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "تاریخچه و فراداده پس از هر تغییر در SharedPreferences خصوصی برنامه ذخیره می‌شوند. زیرنویس‌ها با نوشتن فایل موقت و جایگزینی اتمیک ذخیره می‌شوند تا قطع ناگهانی، فایل نیمه‌کاره باقی نگذارد.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "OS هیچ گزارش خرابی حاوی متن زیرنویس یا مسیر رسانه را به بیرون ارسال نمی‌کند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        notice?.let { message ->
            item { Text(message, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            OutlinedButton(onClick = { refreshSizes() }, modifier = Modifier.fillMaxWidth()) {
                Text("محاسبهٔ دوبارهٔ اندازه‌ها")
            }
        }
    }

    if (confirmClear) {
        Aurora3Dialog(
            title = "پاک‌کردن کش؟",
            message = "فقط فایل‌های موقت کهنهٔ خود برنامه حذف می‌شوند. تبدیل، برش یا خروجی در حال اجرا " +
                "و فایل‌های ناشناخته دست نمی‌خورند. دادهٔ دائمی استودیو حذف نمی‌شود.",
            tone = OsDialogTone.WARNING,
            confirmLabel = "پاک کن",
            onConfirm = {
                confirmClear = false
                busy = true
                scope.launch {
                    val removed = withContext(Dispatchers.IO) {
                        val eligible = CacheCleanupPolicy.eligibleFiles(
                            root = context.cacheDir,
                            activePaths = CacheLeaseRegistry.activePaths(),
                            nowMs = System.currentTimeMillis()
                        )
                        eligible.count { it.delete() }
                    }
                    busy = false
                    notice = if (removed > 0) {
                        "کش پاک شد: $removed فایل موقت کهنه حذف شد."
                    } else {
                        "فایل موقت کهنه‌ای برای پاک‌کردن نبود؛ عملیات در حال اجرا حفظ شد."
                    }
                    refreshSizes()
                }
            },
            dismissLabel = "انصراف",
            onDismiss = { confirmClear = false }
        )
    }
}

private fun directorySize(file: File?): Long {
    if (file == null || !file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf(::directorySize) ?: 0L
}
