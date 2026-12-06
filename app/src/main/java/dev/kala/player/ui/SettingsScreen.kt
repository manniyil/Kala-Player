package dev.kala.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kala.player.LibraryViewModel
import dev.kala.player.model.LayoutMode
import dev.kala.player.model.SortOrder
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: LibraryViewModel) {
    val appContext = LocalContext.current
    val versionName = remember { runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull() ?: "" }
    val prefs by vm.prefsState.collectAsState()
    val scope = rememberCoroutineScope()
    var showAbout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = KalaText) }
            Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = KalaText)
        }

        SectionLabel("Player")
        SwitchRow("Resume playback", "Continue where you stopped", prefs.resumePlayback) { scope.launch { vm.prefs.setResume(it) } }
        SwitchRow("Auto-rotate", "Follow the phone orientation in the player", prefs.autoRotate) { scope.launch { vm.prefs.setRotate(it) } }
        SwitchRow("Double-tap to seek", "Left/right edges jump back and forward", prefs.doubleTapSeek) { scope.launch { vm.prefs.setDoubleTap(it) } }
        ChoiceRow("Seek interval", "${prefs.seekIntervalSec} seconds", listOf(5, 10, 15, 30).map { "$it seconds" }, listOf(5, 10, 15, 30).indexOf(prefs.seekIntervalSec).coerceAtLeast(0)) { i ->
            scope.launch { vm.prefs.setSeekInterval(listOf(5, 10, 15, 30)[i]) }
        }
        ChoiceRow("Hide controls after", "${prefs.controlsTimeoutSec} seconds", listOf(2, 3, 4, 6).map { "$it seconds" }, listOf(2, 3, 4, 6).indexOf(prefs.controlsTimeoutSec).coerceAtLeast(0)) { i ->
            scope.launch { vm.prefs.setTimeout(listOf(2, 3, 4, 6)[i]) }
        }
        ChoiceRow("Default speed", "${prefs.defaultSpeed}x", listOf("0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "2.0x"),
            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).indexOf(prefs.defaultSpeed).coerceAtLeast(0)) { i ->
            scope.launch { vm.prefs.setSpeed(listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)[i]) }
        }

        SectionLabel("Library")
        ChoiceRow("Default layout", if (prefs.layout == LayoutMode.LIST) "List" else "Grid", listOf("List", "Grid"), if (prefs.layout == LayoutMode.LIST) 0 else 1) { i ->
            scope.launch { vm.prefs.setLayout(if (i == 0) LayoutMode.LIST else LayoutMode.GRID) }
        }
        ChoiceRow("Default sort", prefs.sort.label, SortOrder.entries.map { it.label }, SortOrder.entries.indexOf(prefs.sort)) { i ->
            scope.launch { vm.prefs.setSort(SortOrder.entries[i]) }
        }
        Row(Modifier.fillMaxWidth().clickable { vm.rescanAndRefresh() }.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Column {
                Text("Rescan media", color = KalaText, fontSize = 16.sp)
                Text("Ask Android to re-index storage and reload the library", color = KalaText2, fontSize = 13.sp)
            }
        }

        SectionLabel("About")
        Row(Modifier.fillMaxWidth().clickable { showAbout = true }.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Column {
                Text("Kala Player", color = KalaText, fontSize = 16.sp)
                Text("Version $versionName - offline video player", color = KalaText2, fontSize = 13.sp)
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Kala Player $versionName") },
            text = {
                Text(
                    "Offline video player. No account, no ads, no internet permission.\n\n" +
                        "Playback: AndroidX Media3 (ExoPlayer). History and settings are stored only on this device.",
                    color = KalaText2
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("OK") } }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = KalaAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))
    HorizontalDivider(color = KalaSurface2)
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = KalaText, fontSize = 16.sp)
            Text(subtitle, color = KalaText2, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = KalaAccent))
    }
}

@Composable
private fun ChoiceRow(title: String, value: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = KalaText, fontSize = 16.sp)
        }
        Text(value, color = KalaAccent, fontSize = 14.sp)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEachIndexed { i, label ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(i); open = false }.padding(vertical = 10.dp)) {
                            Text(label, color = if (i == selected) KalaAccent else KalaText, fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}
