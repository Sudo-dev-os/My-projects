package com.sudodevos.tinyasr

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.FloatingGlassNavBar
import com.sudodevos.tinyasr.ui.components.NavTabItem
import com.sudodevos.tinyasr.ui.screens.ImportScreen
import com.sudodevos.tinyasr.ui.screens.LibraryScreen
import com.sudodevos.tinyasr.ui.screens.LiveStudioScreen
import com.sudodevos.tinyasr.ui.screens.ModelsScreen
import com.sudodevos.tinyasr.ui.screens.VideoStudioScreen
import com.sudodevos.tinyasr.ui.theme.AuroraGlassBackdrop
import com.sudodevos.tinyasr.ui.theme.TinyAsrGlassTheme

class MainActivity : ComponentActivity() {
    private val vm: TinyAsrViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val tabs = listOf(
            NavTabItem("live", "Live", Icons.Rounded.Mic),
            NavTabItem("video", "Video", Icons.Rounded.Videocam),
            NavTabItem("import", "Import", Icons.Rounded.CloudUpload),
            NavTabItem("library", "Library", Icons.Rounded.History),
            NavTabItem("models", "Models", Icons.Rounded.Language)
        )

        setContent {
            TinyAsrGlassTheme {
                val activeTab by vm.activeTab.collectAsState()
                val liveState by vm.live.collectAsState()

                AuroraGlassBackdrop(isActivePulse = liveState.isRecording) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        Crossfade(targetState = activeTab, label = "tabCrossfade") { tab ->
                            when (tab) {
                                "live" -> LiveStudioScreen(vm)
                                "video" -> VideoStudioScreen(vm)
                                "import" -> ImportScreen(vm)
                                "library" -> LibraryScreen(vm)
                                "models" -> ModelsScreen(vm)
                            }
                        }

                        FloatingGlassNavBar(
                            items = tabs,
                            selectedId = activeTab,
                            onSelect = { vm.setTab(it) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
        if (uri != null) {
            vm.transcribeMediaUri(uri)
        }
    }
}
