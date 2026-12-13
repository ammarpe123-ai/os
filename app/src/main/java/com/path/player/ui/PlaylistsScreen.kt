package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.library.LocalPlaylistPolicy
import com.path.player.feature.library.PlaylistQueuePolicy
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.OsSectionHeader

@Composable
internal fun PlaylistsScreen(
    state: LibraryUiState,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddVideos: (String, List<String>) -> Unit,
    onRemoveVideo: (String, String) -> Unit,
    onMoveVideo: (String, Int, Int) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onPlayQueue: (List<LibraryVideo>) -> Unit,
    modifier: Modifier = Modifier
) {
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var addTarget by remember { mutableStateOf<String?>(null) }
    val selected = state.playlists.firstOrNull { it.id == state.selectedPlaylistId }
    val videosByUri = remember(state.videos) { state.videos.associateBy { it.uri } }
    val playlistItems = selected?.videoUris?.map { uri -> uri to videosByUri[uri] }.orEmpty()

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
                title = "فهرست‌های پخش",
                subtitle = "چند ویدیو را پشت سر هم بچین و بدون توقف تماشا کن"
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("فهرست تازه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.take(LocalPlaylistPolicy.MAX_NAME_LENGTH + 4) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("مثلاً آخر هفته", color = OsPalette.textMuted) },
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                onCreatePlaylist(newName)
                                newName = ""
                            },
                            enabled = newName.isNotBlank() && state.playlists.size < LocalPlaylistPolicy.MAX_PLAYLISTS,
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.background)
                        ) { Text("ساخت") }
                    }
                }
            }
        }

        if (state.playlistError != null) {
            item { OsErrorCard(state.playlistError) }
        }

        if (state.playlists.isEmpty()) {
            item {
                OsEmptyState(
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    title = "هنوز فهرستی نساخته‌ای",
                    message = "یک فهرست بساز، ویدیوها را از کتابخانه اضافه کن و همه را پشت سر هم پخش کن."
                )
            }
        } else {
            item { OsSectionHeader("فهرست‌های من", "PLAYLISTS") }
            items(state.playlists, key = { it.id }) { playlist ->
                val active = playlist.id == state.selectedPlaylistId
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onSelectPlaylist(if (active) null else playlist.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) OsPalette.accentContainer else OsPalette.card,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (active) OsPalette.accent.copy(alpha = 0.5f) else OsPalette.border
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                                .background(if (active) OsPalette.accent else OsPalette.surfaceRaised),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.PlaylistPlay,
                                contentDescription = null,
                                tint = if (active) OsPalette.background else OsPalette.accent
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(playlist.name, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text("${playlist.videoUris.size} ویدیو", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { renameTarget = playlist.id to playlist.name }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "تغییر نام", tint = OsPalette.textMuted)
                        }
                        IconButton(onClick = { deleteTarget = playlist.id }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف فهرست", tint = OsPalette.error)
                        }
                    }
                }
            }
        }

        if (selected != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(selected.name, color = OsPalette.accent, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${selected.videoUris.size} ویدیو • صف پخش حداکثر ${PlaylistQueuePolicy.MAX_QUEUE_ITEMS} مورد",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = { addTarget = selected.id }) {
                                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("افزودن", color = OsPalette.accent)
                            }
                        }
                        val playable = playlistItems.filter { it.second != null }
                        val unavailable = playlistItems.size - playable.size
                        if (unavailable > 0) {
                            Text(
                                "$unavailable ویدیو در کتابخانهٔ فعلی پیدا نشد و از صف پخش کنار گذاشته می‌شود.",
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = { onPlayQueue(playable.mapNotNull { it.second }) },
                            enabled = playable.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.background)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("پخش همه (${playable.size})")
                        }
                        if (selected.videoUris.isEmpty()) {
                            Text(
                                "هنوز ویدیویی به این فهرست اضافه نشده است.",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            playlistItems.forEachIndexed { index, (uri, video) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        "${index + 1}",
                                        color = OsPalette.textMuted,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.width(22.dp)
                                    )
                                    Text(
                                        video?.displayName ?: "فایل در دسترس نیست",
                                        color = if (video == null) OsPalette.textMuted else OsPalette.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onMoveVideo(selected.id, index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "بالا", tint = OsPalette.textMuted, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onMoveVideo(selected.id, index, index + 1) },
                                        enabled = index < selected.videoUris.lastIndex,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "پایین", tint = OsPalette.textMuted, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { video?.let(onPlay) },
                                        enabled = video != null,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "پخش", tint = OsPalette.accent, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onRemoveVideo(selected.id, uri) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف از فهرست", tint = OsPalette.error, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "فهرست‌های پخش فقط مسیر ویدیوها را نگه می‌دارند؛ فایل رسانه کپی یا جابه‌جا نمی‌شود و دسترسی همچنان به مجوزهای گوشی وابسته است.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    renameTarget?.let { (id, currentName) ->
        var value by remember(id) { mutableStateOf(currentName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("تغییر نام فهرست") },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(LocalPlaylistPolicy.MAX_NAME_LENGTH + 4) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenamePlaylist(id, value)
                        renameTarget = null
                    },
                    enabled = value.isNotBlank()
                ) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("لغو") } }
        )
    }

    deleteTarget?.let { id ->
        val name = state.playlists.firstOrNull { it.id == id }?.name ?: "این فهرست"
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف فهرست") },
            text = { Text("«$name» حذف شود؟ فایل‌های ویدیو حذف نمی‌شوند.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlaylist(id)
                    deleteTarget = null
                }) { Text("حذف", color = OsPalette.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("لغو") } }
        )
    }

    addTarget?.let { playlistId ->
        AddVideosDialog(
            videos = state.videos,
            onDismiss = { addTarget = null },
            onConfirm = { uris ->
                onAddVideos(playlistId, uris)
                addTarget = null
            }
        )
    }
}

@Composable
private fun AddVideosDialog(
    videos: List<LibraryVideo>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val filtered = remember(videos, query) {
        val normalized = com.path.player.library.normalizeLibrarySearchText(query)
        videos.filter {
            normalized.isBlank() || com.path.player.library.normalizeLibrarySearchText(it.displayName).contains(normalized)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن ویدیو از کتابخانه") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("جست‌وجو") }
                )
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(filtered, key = { it.uri }) { video ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selected = if (video.uri in selected) selected - video.uri else selected + video.uri
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = video.uri in selected,
                                onCheckedChange = {
                                    selected = if (video.uri in selected) selected - video.uri else selected + video.uri
                                }
                            )
                            Text(
                                video.displayName,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected.toList()) }, enabled = selected.isNotEmpty()) {
                Text("افزودن ${selected.size} مورد")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
