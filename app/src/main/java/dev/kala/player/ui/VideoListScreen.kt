package dev.kala.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kala.player.LibraryViewModel
import dev.kala.player.Screen
import dev.kala.player.VideoSource
import dev.kala.player.data.FileOpResult
import dev.kala.player.model.LayoutMode
import dev.kala.player.model.SortOrder
import dev.kala.player.model.VideoItem
import dev.kala.player.model.metaLine
import dev.kala.player.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun rememberThumb(vm: LibraryViewModel, item: VideoItem): ImageBitmap? {
    val thumb by produceState<ImageBitmap?>(initialValue = null, item.uri) {
        value = withContext(Dispatchers.IO) { vm.repo.loadThumbnail(item)?.asImageBitmap() }
    }
    return thumb
}

@Composable
fun VideoListScreen(vm: LibraryViewModel, source: VideoSource, title: String) {
    val prefs by vm.prefsState.collectAsState()
    val videosState by vm.videos.collectAsState()
    val history by vm.history.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoItem?>(null) }
    var deleteTarget by remember { mutableStateOf<VideoItem?>(null) }
    var infoTarget by remember { mutableStateOf<VideoItem?>(null) }

    var pendingOp by remember { mutableStateOf<(() -> Unit)?>(null) }
    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        vm.refresh()
    }

    fun handleResult(result: FileOpResult, successToast: String) {
        when (result) {
            is FileOpResult.Success -> { Toast.makeText(context, successToast, Toast.LENGTH_SHORT).show(); vm.refresh() }
            is FileOpResult.NeedsConsent -> {
                runCatching { consentLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(result.sender).build()) }
            }
            is FileOpResult.Failure -> Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
        }
    }

    val base = vm.videosFor(source, prefs.sort)
    val shown = base.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KalaText)
            }
            if (searchActive) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search videos", color = KalaText2) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KalaText, unfocusedTextColor = KalaText,
                        focusedBorderColor = KalaAccent, unfocusedBorderColor = KalaSurface2, cursorColor = KalaAccent
                    )
                )
                IconButton(onClick = { searchActive = false; query = "" }) { Icon(Icons.Default.Search, "Close search", tint = KalaText2) }
            } else {
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = KalaText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { searchActive = true }) { Icon(Icons.Default.Search, "Search", tint = KalaText) }
                IconButton(onClick = {
                    scope.launch { vm.prefs.setLayout(if (prefs.layout == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST) }
                }) {
                    Icon(if (prefs.layout == LayoutMode.LIST) AppIcons.GridView else Icons.Default.List, "Toggle layout", tint = KalaText)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (shown.size == 1) "1 video" else "${shown.size} videos", color = KalaText2, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Box {
                TextButton(onClick = { sortMenu = true }) { Text("Sort: ${prefs.sort.label}", color = KalaText2, fontSize = 13.sp) }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(text = { Text(order.label) }, onClick = {
                            sortMenu = false; scope.launch { vm.prefs.setSort(order) }
                        })
                    }
                }
            }
        }

        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (query.isBlank()) "Nothing here yet" else "No matches for \"$query\"", color = KalaText2)
            }
            return@Column
        }

        val open: (VideoItem) -> Unit = { v ->
            val idx = shown.indexOf(v).coerceAtLeast(0)
            vm.navigate(Screen.Player(shown, idx))
        }

        if (prefs.layout == LayoutMode.LIST) {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(shown, key = { it.uri }) { v ->
                    VideoRow(vm, v, history[v.uri]?.positionMs, history[v.uri]?.watched == true,
                        onClick = { open(v) },
                        onMenu = { action -> when (action) {
                            VideoAction.PLAY -> open(v)
                            VideoAction.INFO -> infoTarget = v
                            VideoAction.RENAME -> renameTarget = v
                            VideoAction.DELETE -> deleteTarget = v
                            VideoAction.SHARE -> shareVideo(context, v)
                            VideoAction.OPEN_WITH -> openWith(context, v)
                            VideoAction.FAVOURITE -> vm.toggleFavourite(v)
                            VideoAction.QUEUE -> { vm.toggleQueue(v); Toast.makeText(context, "Queue updated", Toast.LENGTH_SHORT).show() }
                        }},
                        favourite = history[v.uri]?.favourite == true,
                        queued = history[v.uri]?.queued == true
                    )
                }
            }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(12.dp)) {
                gridItems(shown, key = { it.uri }) { v ->
                    Column(Modifier.padding(8.dp).clickable { open(v) }) {
                        ThumbBox(vm, v, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        Spacer(Modifier.height(6.dp))
                        Text(v.name, color = KalaText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(formatDuration(v.durationMs), color = KalaText2, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    renameTarget?.let { v ->
        var newName by remember { mutableStateOf(v.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget = null
                    scope.launch { handleResult(vm.repo.rename(v, newName.trim()), "Renamed") }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { v ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete video?") },
            text = { Text(v.name, color = KalaText2) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        handleResult(vm.repo.delete(v), "Deleted")
                        vm.removeHistory(v.uri)
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    infoTarget?.let { v -> VideoInfoDialog(v) { infoTarget = null } }
}

enum class VideoAction { PLAY, INFO, RENAME, DELETE, SHARE, OPEN_WITH, FAVOURITE, QUEUE }

@Composable
fun ThumbBox(vm: LibraryViewModel, v: VideoItem, modifier: Modifier) {
    val thumb = rememberThumb(vm, v)
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(KalaSurface2)) {
        if (thumb != null) {
            Image(bitmap = thumb, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(AppIcons.Folder, contentDescription = null, tint = KalaSurface, modifier = Modifier.align(Alignment.Center).size(36.dp))
        }
        if (v.durationMs > 0) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).background(KalaBg, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
            ) { Text(formatDuration(v.durationMs), color = KalaText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun VideoRow(
    vm: LibraryViewModel, v: VideoItem, resumeMs: Long?, watched: Boolean,
    onClick: () -> Unit, onMenu: (VideoAction) -> Unit, favourite: Boolean, queued: Boolean
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            ThumbBox(vm, v, Modifier.width(150.dp).aspectRatio(16f / 9f))
            if (resumeMs != null && resumeMs > 5000 && !watched && v.durationMs > 0) {
                val frac = (resumeMs.toFloat() / v.durationMs).coerceIn(0f, 1f)
                Box(Modifier.align(Alignment.BottomStart).width(150.dp).height(3.dp).background(KalaSurface2)) {
                    Box(Modifier.fillMaxWidth(frac).height(3.dp).background(KalaAccent))
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(v.name, color = KalaText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(metaLine(v), color = KalaText2, fontSize = 12.sp)
            if (resumeMs != null && resumeMs > 5000 && !watched) {
                Text("Resume from ${formatDuration(resumeMs)}", color = KalaAccent, fontSize = 12.sp)
            } else if (watched) {
                Text("Watched", color = KalaText2.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Options", tint = KalaText2) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Play") }, onClick = { menu = false; onMenu(VideoAction.PLAY) })
                DropdownMenuItem(text = { Text(if (favourite) "Remove favourite" else "Favourite") }, onClick = { menu = false; onMenu(VideoAction.FAVOURITE) })
                DropdownMenuItem(text = { Text(if (queued) "Remove from queue" else "Add to queue") }, onClick = { menu = false; onMenu(VideoAction.QUEUE) })
                DropdownMenuItem(text = { Text("Video info") }, onClick = { menu = false; onMenu(VideoAction.INFO) })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onMenu(VideoAction.RENAME) })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; onMenu(VideoAction.SHARE) })
                DropdownMenuItem(text = { Text("Open with...") }, onClick = { menu = false; onMenu(VideoAction.OPEN_WITH) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onMenu(VideoAction.DELETE) })
            }
        }
    }
}

@Composable
fun VideoInfoDialog(v: VideoItem, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Video info", fontSize = 18.sp) },
        text = {
            Column {
                InfoRow("Name", v.name)
                InfoRow("Duration", formatDuration(v.durationMs))
                InfoRow("Resolution", if (v.width > 0) "${v.width}×${v.height}" else "Unknown")
                InfoRow("Size", dev.kala.player.util.formatSize(v.sizeBytes))
                InfoRow("Modified", dev.kala.player.util.formatDate(v.dateModifiedSec))
                InfoRow("Folder", v.bucketName)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = KalaText2, fontSize = 13.sp, modifier = Modifier.width(86.dp))
        Text(value, color = KalaText, fontSize = 13.sp)
    }
}

fun shareVideo(context: android.content.Context, v: VideoItem) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/*"
        putExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(v.uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share video")) }
}

fun openWith(context: android.content.Context, v: VideoItem) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(android.net.Uri.parse(v.uri), "video/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try { context.startActivity(Intent.createChooser(intent, "Open with")) }
    catch (e: ActivityNotFoundException) { Toast.makeText(context, "No other player found", Toast.LENGTH_SHORT).show() }
}
