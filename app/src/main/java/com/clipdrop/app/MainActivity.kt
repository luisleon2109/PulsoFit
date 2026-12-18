package com.clipdrop.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import com.clipdrop.app.ui.ClipDropTheme
import com.clipdrop.app.ui.DownloadScreen
import com.clipdrop.app.ui.LibraryScreen
import com.clipdrop.app.ui.LocalClip
import com.clipdrop.app.ui.MainViewModel
import com.clipdrop.app.ui.QueueScreen
import com.clipdrop.app.ui.SettingsScreen
import com.clipdrop.app.ui.isDarkFor

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val settings by vm.settings.collectAsState()
            val dark = isDarkFor(settings.theme)
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            ClipDropTheme(dark) { Root() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) vm.checkClipboard()
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND && i.type == "text/plain") {
            vm.onSharedText(i.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    @androidx.compose.runtime.Composable
    private fun Root() {
        val c = LocalClip.current
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val snack = remember { SnackbarHostState() }
        val tasks by vm.tasks.collectAsState()
        val activeCount = tasks.count { it.active }

        LaunchedEffect(Unit) { vm.messages.collect { snack.showSnackbar(it) } }
        LaunchedEffect(Unit) { vm.goQueue.collect { tab = 1 } }

        Scaffold(
            containerColor = c.bg,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar(containerColor = c.bg, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    val tabs = listOf<Pair<String, ImageVector>>(
                        "Descargar" to Icons.Default.Download, "Cola" to Icons.Default.Queue,
                        "Galería" to Icons.Default.VideoLibrary, "Ajustes" to Icons.Default.Settings,
                    )
                    tabs.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = {
                                if (i == 1 && activeCount > 0) BadgedBox({ Badge(containerColor = c.accent) { Text("$activeCount") } }) { Icon(icon, label) }
                                else Icon(icon, label)
                            },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.accent, selectedTextColor = c.accent,
                                indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                unselectedIconColor = c.textSecondary, unselectedTextColor = c.textSecondary,
                            ),
                        )
                    }
                }
            },
        ) { pad ->
            androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
                when (tab) {
                    0 -> DownloadScreen(vm) { tab = 1 }
                    1 -> QueueScreen(vm)
                    2 -> LibraryScreen(vm)
                    else -> SettingsScreen(vm)
                }
            }
        }
    }
}
