package com.path.player.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.library.LibraryVideo

private val PlaylistSurface = Color(0xFF171D2A)
private val PlaylistText = Color(0xFFF4F2FA)
private val PlaylistMuted = Color(0xFF929BAE)
private val PlaylistAccent = Color(0xFFB9A5FF)
private val PlaylistDanger = Color(0xFFFF858F)

@Composable
internal fun LocalPlaylistPanel(
    playlists: List<LocalPlaylist>,
    selectedPlaylistId: String?,
    playlistItems: List<Pair<String, LibraryVideo?>>,
    onCreate: (String) -> Unit,
    onSelect: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onAddFiltered: (String) -> Unit,
    onRemoveVideo: (String, String) -> Unit,
    onMoveVideo: (String, Int, Int) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onPlayAll: (List<LibraryVideo>) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var renameName by remember { mutableStateOf("") }
    var renamingId by remember { mutableStateOf<String?>(null) }
    val selected = playlists.firstOrNull { it.id == selectedPlaylistId }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PlaylistSurface)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("فهرست‌های پخش آفلاین", color = PlaylistText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(LocalPlaylistPolicy.MAX_NAME_LENGTH + 8) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("نام فهرست جدید", fontSize = 10.sp) },
                    shape = RoundedCornerShape(10.dp)
                )
                Button(
                    onClick = {
                        onCreate(newName)
                        newName = ""
                    },
                    enabled = newName.isNotBlank() && playlists.size < LocalPlaylistPolicy.MAX_PLAYLISTS,
                    colors = ButtonDefaults.buttonColors(containerColor = PlaylistAccent, contentColor = Color(0xFF15111F))
                ) { Text("ساخت", fontSize = 10.sp) }
            }
            if (playlists.isEmpty()) {
                Text("هنوز فهرست پخشی نساخته‌ای.", color = PlaylistMuted, fontSize = 10.sp)
            } else {
                playlists.forEach { playlist ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { onSelect(playlist.id) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (playlist.id == selectedPlaylistId) Color(0xFF302A49) else Color.Transparent,
                                contentColor = if (playlist.id == selectedPlaylistId) PlaylistAccent else PlaylistText
                            )
                        ) {
                            Text(
                                "${playlist.name}  •  ${playlist.videoUris.size}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 10.sp
                            )
                        }
                        TextButton(onClick = {
                            renamingId = playlist.id
                            renameName = playlist.name
                        }) { Text("تغییرنام", color = PlaylistMuted, fontSize = 9.sp) }
                        TextButton(onClick = { onDelete(playlist.id) }) {
                            Text("حذف", color = PlaylistDanger, fontSize = 9.sp)
                        }
                    }
                    if (renamingId == playlist.id) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = renameName,
                                onValueChange = { renameName = it.take(LocalPlaylistPolicy.MAX_NAME_LENGTH + 8) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("نام جدید", fontSize = 9.sp) }
                            )
                            TextButton(onClick = {
                                onRename(playlist.id, renameName)
                                renamingId = null
                            }, enabled = renameName.isNotBlank()) { Text("ذخیره", color = PlaylistAccent, fontSize = 9.sp) }
                            TextButton(onClick = { renamingId = null }) { Text("لغو", color = PlaylistMuted, fontSize = 9.sp) }
                        }
                    }
                }
            }
            if (selected != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(selected.name, color = PlaylistAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("${selected.videoUris.size} ویدیو در فهرست", color = PlaylistMuted, fontSize = 9.sp)
                    }
                    TextButton(onClick = { onAddFiltered(selected.id) }) {
                        Text("افزودن نتایج فیلترشده", color = PlaylistAccent, fontSize = 9.sp)
                    }
                    val playableUris = PlaylistQueuePolicy.playableUris(
                        playlistItems.map { (uri, video) -> uri to (video != null) }
                    )
                    val playableVideos = playableUris.mapNotNull { uri ->
                        playlistItems.firstOrNull { it.first == uri }?.second
                    }
                    TextButton(
                        onClick = { onPlayAll(playableVideos) },
                        enabled = playableVideos.isNotEmpty()
                    ) {
                        Text("پخش همه (" + playableVideos.size + ")", color = PlaylistAccent, fontSize = 9.sp)
                    }
                }
                val unavailableCount = playlistItems.count { it.second == null }
                if (unavailableCount > 0) {
                    Text("$unavailableCount ویدیو فعلاً در کتابخانهٔ اسکن‌شده در دسترس نیست و از صف پخش کنار گذاشته می‌شود.",
                        color = PlaylistMuted, fontSize = 9.sp)
                }
                if (selected.videoUris.isEmpty()) {
                    Text("برای افزودن ویدیو، فهرست را انتخاب کن و نتایج کتابخانه را به آن اضافه کن.", color = PlaylistMuted, fontSize = 9.sp)
                } else if (playlistItems.isEmpty()) {
                    Text("ویدیوهای این فهرست در کتابخانهٔ فعلی پیدا نشدند؛ ممکن است پوشه یا دسترسی ذخیره‌سازی تغییر کرده باشد.", color = PlaylistMuted, fontSize = 9.sp)
                } else {
                    playlistItems.forEach { (uri, video) ->
                        val index = selected.videoUris.indexOf(uri)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                video?.displayName ?: "فایل در دسترس نیست",
                                color = if (video == null) PlaylistMuted else PlaylistText,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onMoveVideo(selected.id, index, index - 1) },
                                enabled = index > 0
                            ) { Text("↑", color = PlaylistMuted, fontSize = 12.sp) }
                            TextButton(
                                onClick = { onMoveVideo(selected.id, index, index + 1) },
                                enabled = index in 0 until selected.videoUris.lastIndex
                            ) { Text("↓", color = PlaylistMuted, fontSize = 12.sp) }
                            TextButton(onClick = { video?.let(onPlay) }, enabled = video != null) {
                                Text("پخش", color = PlaylistAccent, fontSize = 9.sp)
                            }
                            TextButton(onClick = { onRemoveVideo(selected.id, uri) }) {
                                Text("حذف", color = PlaylistDanger, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
