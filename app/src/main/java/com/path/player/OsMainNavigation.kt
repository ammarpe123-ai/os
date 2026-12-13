package com.path.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo

internal enum class OsMainDestination(val label: String, val title: String, val subtitle: String) {
    LIBRARY("کتابخانه", "کتابخانهٔ من", "همهٔ ویدیوهای در دسترس"),
    FOLDERS("پوشه‌ها", "پوشه‌های رسانه", "مدیریت پوشه‌های انتخاب‌شده"),
    HISTORY("تاریخچه", "تاریخچهٔ تماشا", "بازگشت به آخرین نقطهٔ پخش"),
    SETTINGS("تنظیمات", "تنظیمات OS", "شخصی‌سازی تجربهٔ پخش")
}

@Composable
internal fun OsBottomNavigationBar(
    selected: OsMainDestination,
    onSelect: (OsMainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().background(OsPalette.surface).padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OsMainDestination.values().forEach { destination ->
            val active = selected == destination
            Button(
                onClick = { onSelect(destination) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (active) OsPalette.surfaceRaised else Color.Transparent,
                    contentColor = if (active) OsPalette.accent else OsPalette.textSecondary
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 9.dp)
            ) {
                Text(destination.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun OsDestinationPage(
    destination: OsMainDestination,
    videos: List<LibraryVideo>,
    historyEntries: List<MediaLibraryEntry>,
    folderSelected: Boolean,
    isScanning: Boolean,
    errorMessage: String?,
    storageStatus: String?,
    onChooseFolder: () -> Unit,
    onRescan: () -> Unit,
    onClearFolder: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onResume: (MediaLibraryEntry) -> Unit,
    onRemoveHistory: (MediaLibraryEntry) -> Unit,
    onClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .background(OsPalette.background).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(destination.title, color = OsPalette.textPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(destination.subtitle, color = OsPalette.textSecondary, fontSize = 12.sp)
        if (storageStatus != null) Text(storageStatus, color = OsPalette.accent, fontSize = 11.sp)
        when (destination) {
            OsMainDestination.LIBRARY -> Unit
            OsMainDestination.FOLDERS -> {
                Card(colors = CardDefaults.cardColors(containerColor = OsPalette.surface)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (folderSelected) "پوشهٔ انتخاب‌شده آمادهٔ مدیریت است." else "برای نمایش ویدیوهای یک پوشه، دسترسی آن را انتخاب کن.", color = OsPalette.textPrimary, fontSize = 13.sp)
                        Button(onClick = onChooseFolder) { Text(if (folderSelected) "تغییر پوشه" else "انتخاب پوشه") }
                        if (folderSelected) {
                            OutlinedButton(onClick = onRescan, enabled = !isScanning) { Text(if (isScanning) "در حال اسکن…" else "اسکن دوباره") }
                            OutlinedButton(onClick = onClearFolder) { Text("حذف از فهرست پوشه‌های OS") }
                        }
                        if (errorMessage != null) Text(errorMessage, color = OsPalette.error, fontSize = 11.sp)
                    }
                }
                if (isScanning) Text("در حال خواندن فایل‌های پوشه…", color = OsPalette.accent)
                if (videos.isEmpty() && folderSelected && !isScanning) Text("ویدیویی برای نمایش پیدا نشد یا پوشه هنوز اسکن نشده است.", color = OsPalette.textSecondary)
                videos.forEach { video -> LibraryVideoRow(video = video, onPlay = { onPlay(video) }) }
            }
            OsMainDestination.HISTORY -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ویدیوهای اخیر: ${historyEntries.size}", color = OsPalette.textSecondary, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onClearHistory, enabled = historyEntries.isNotEmpty()) { Text("پاک‌کردن") }
                }
                if (historyEntries.isEmpty()) Text("هنوز سابقهٔ پخشی ثبت نشده است.", color = OsPalette.textSecondary)
                else historyEntries.forEach { entry ->
                    Card(colors = CardDefaults.cardColors(containerColor = OsPalette.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(entry.displayName, color = OsPalette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("ادامه از ${entry.lastPositionMs / 1000} ثانیه", color = OsPalette.textSecondary, fontSize = 10.sp)
                            }
                            Button(onClick = { onResume(entry) }) { Text("ادامه") }
                            OutlinedButton(onClick = { onRemoveHistory(entry) }) { Text("حذف") }
                        }
                    }
                }
            }
            OsMainDestination.SETTINGS -> {
                Card(colors = CardDefaults.cardColors(containerColor = OsPalette.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ظاهر", color = OsPalette.accent, fontWeight = FontWeight.Bold)
                        Text("تم تیرهٔ OS فعال است.", color = OsPalette.textPrimary)
                        Text("تنظیمات پیشرفتهٔ پخش و زیرنویس از پنل‌های موجود در صفحهٔ پخش قابل دسترسی‌اند.", color = OsPalette.textSecondary, fontSize = 11.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = OsPalette.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("حریم خصوصی", color = OsPalette.accent, fontWeight = FontWeight.Bold)
                        Text("کتابخانه و تاریخچه در این پوسته به‌صورت محلی نمایش داده می‌شوند. کنترل‌های پردازش ابری AI در این صفحه هنوز پیاده‌سازی نشده‌اند.", color = OsPalette.textSecondary, fontSize = 11.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = OsPalette.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("دربارهٔ برنامه", color = OsPalette.accent, fontWeight = FontWeight.Bold)
                        Text("OS Media Player", color = OsPalette.textPrimary)
                        Text("نسخهٔ نصب‌شده: ${BuildConfig.VERSION_NAME}", color = OsPalette.textSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
