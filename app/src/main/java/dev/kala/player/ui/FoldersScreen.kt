package dev.kala.player.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.documentfile.provider.DocumentFile
import dev.kala.player.LibraryViewModel
import dev.kala.player.Screen
import dev.kala.player.VideoSource
import dev.kala.player.model.FolderItem
import dev.kala.player.model.countUnwatched

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FoldersScreen(vm: LibraryViewModel, onRequestPermission: () -> Unit) {
    val folders by vm.folders.collectAsState()
    val loading by vm.loading.collectAsState()
    val granted by vm.permissionGranted.collectAsState()
    val history by vm.history.collectAsState()
    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var infoFolder by remember { mutableStateOf<FolderItem?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingFolderName by remember { mutableStateOf("") }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null && pendingFolderName.isNotBlank()) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                val tree = DocumentFile.fromTreeUri(context, uri)
                tree?.createDirectory(pendingFolderName)
            }
            vm.rescanAndRefresh()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searchActive) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search folders", color = KalaText2) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KalaText, unfocusedTextColor = KalaText,
                        focusedBorderColor = KalaAccent, unfocusedBorderColor = KalaSurface2,
                        cursorColor = KalaAccent
                    )
                )
                IconButton(onClick = { searchActive = false; query = "" }) {
                    Icon(Icons.Default.Search, contentDescription = "Close search", tint = KalaText2)
                }
            } else {
                Text("Folders", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = KalaText, modifier = Modifier.weight(1f))
                IconButton(onClick = { newFolderDialog = true }) {
                    Icon(AppIcons.FolderNew, contentDescription = "New folder", tint = KalaText)
                }
                IconButton(onClick = { searchActive = true }) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = KalaText)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = KalaText)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Recently played") }, onClick = {
                            menuOpen = false; vm.navigate(Screen.Videos(VideoSource.Recents, "Recently played"))
                        })
                        DropdownMenuItem(text = { Text("Favourites") }, onClick = {
                            menuOpen = false; vm.navigate(Screen.Videos(VideoSource.Favourites, "Favourites"))
                        })
                        DropdownMenuItem(text = { Text("Play queue") }, onClick = {
                            menuOpen = false; vm.navigate(Screen.Videos(VideoSource.Queue, "Play queue"))
                        })
                        DropdownMenuItem(text = { Text("Rescan media") }, onClick = {
                            menuOpen = false; vm.rescanAndRefresh()
                        })
                        DropdownMenuItem(text = { Text("Settings") }, onClick = {
                            menuOpen = false; vm.navigate(Screen.Settings)
                        })
                    }
                }
            }
        }

        when {
            !granted -> PermissionView(onRequestPermission)
            loading && folders.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = KalaAccent)
            }
            else -> {
                val filtered = folders.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
                if (filtered.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (query.isBlank()) "No videos found on this device" else "No folders match \"$query\"", color = KalaText2)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { vm.rescanAndRefresh() }) { Text("Rescan") }
                    }
                } else {
                    PullToRefreshBox(
                        isRefreshing = loading,
                        onRefresh = { vm.rescanAndRefresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(filtered, key = { it.bucketId }) { folder ->
                                FolderRow(
                                    folder = folder,
                                    unwatched = countUnwatched(folder.videos, history.keys),
                                    onClick = { vm.navigate(Screen.Videos(VideoSource.Bucket(folder.bucketId, folder.name), folder.name)) },
                                    onInfo = { infoFolder = folder }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (newFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolderDialog = false },
            title = { Text("New folder") },
            text = {
                Column {
                    Text("Pick a location, then the folder is created there. Add videos to it with your file manager.", color = KalaText2, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Folder name") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        pendingFolderName = name.trim()
                        newFolderDialog = false
                        treeLauncher.launch(null)
                    }
                }) { Text("Choose location") }
            },
            dismissButton = { TextButton(onClick = { newFolderDialog = false }) { Text("Cancel") } }
        )
    }

    infoFolder?.let { f ->
        val totalSize = f.videos.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { infoFolder = null },
            title = { Text(f.name) },
            text = { Text((if (f.videoCount == 1) "1 video  •  " else "${f.videoCount} videos  •  ") + dev.kala.player.util.formatSize(totalSize), color = KalaText2) },
            confirmButton = { TextButton(onClick = { infoFolder = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun FolderRow(folder: FolderItem, unwatched: Int, onClick: () -> Unit, onInfo: () -> Unit) {
    var rowMenu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(AppIcons.Folder, contentDescription = null, tint = Color(0xFF606A78), modifier = Modifier.size(52.dp))
            if (unwatched > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(22.dp).padding(0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxSize().background(KalaBadge, CircleShape))
                    Text(if (unwatched > 99) "99" else unwatched.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.name, color = KalaText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos", color = KalaText2, fontSize = 13.sp)
        }
        Box {
            IconButton(onClick = { rowMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Folder options", tint = KalaText2)
            }
            DropdownMenu(expanded = rowMenu, onDismissRequest = { rowMenu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { rowMenu = false; onClick() })
                DropdownMenuItem(text = { Text("Folder info") }, onClick = { rowMenu = false; onInfo() })
            }
        }
    }
}

@Composable
private fun PermissionView(onRequestPermission: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Kala Player plays the videos stored on this device.", color = KalaText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text("Allow access to your videos so the app can find them. Everything stays on the device - no account, no internet.", color = KalaText2, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequestPermission) { Text("Allow access") }
    }
}
