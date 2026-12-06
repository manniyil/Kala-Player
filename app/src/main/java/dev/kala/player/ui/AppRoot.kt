package dev.kala.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dev.kala.player.LibraryViewModel
import dev.kala.player.Screen

@Composable
fun AppRoot(vm: LibraryViewModel) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE

    val grantedNow = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    LaunchedEffect(grantedNow) { if (grantedNow) vm.setPermission(true) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setPermission(granted)
    }

    val stack by vm.screenStack.collectAsState()
    val current = stack.last()

    if (current !is Screen.Player) {
        BackHandler { if (!vm.back()) { /* let system handle: leave app */ } }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = KalaBg) {
        Box(Modifier.fillMaxSize()) {
            when (current) {
                is Screen.Folders -> FoldersScreen(vm) { launcher.launch(permission) }
                is Screen.Videos -> VideoListScreen(vm, current.source, current.title)
                is Screen.Player -> PlayerScreen(vm, current.items, current.startIndex) { vm.back() }
                is Screen.Settings -> SettingsScreen(vm)
            }
        }
    }
}
