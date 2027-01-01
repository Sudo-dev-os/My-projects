package com.sudodevos.tinyasr.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.sudodevos.tinyasr.core.engine.toDisplayText
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.GlassCard
import com.sudodevos.tinyasr.ui.components.GlassPill
import com.sudodevos.tinyasr.ui.theme.GlassColors
import java.io.File
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun VideoStudioScreen(vm: TinyAsrViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val live by vm.live.collectAsState()

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermissions = result.values.all { it }
    }

    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var currentVideoFile by remember { mutableStateOf<File?>(null) }
    var startTimeMs by remember { mutableStateOf(0L) }

    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    LaunchedEffect(hasPermissions, lensFacing) {
        if (!hasPermissions) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HD))
                .build()
            val vc = VideoCapture.withOutput(recorder)
            videoCapture = vc
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            if (live.isRecording) vm.stopLiveRecording()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 104.dp)
    ) {
        GlassCard(
            cornerRadius = 30.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            if (!hasPermissions) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Icon(Icons.Rounded.Videocam, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Video Studio", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = GlassColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Record video with live on-device glass captions powered by TinyASR.",
                        fontSize = 14.sp,
                        color = GlassColors.TextSecondary
                    )
                    Spacer(Modifier.height(18.dp))
                    GlassPill(
                        label = "Grant Camera & Mic",
                        icon = Icons.Rounded.Videocam,
                        selected = true,
                        onClick = {
                            permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                        }
                    )
                }
            } else {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(30.dp))
                )

                // Top Overlay HUD
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPill(
                        label = if (isRecordingVideo) {
                            String.format(Locale.US, "REC %02d:%02d", live.elapsedSec / 60, live.elapsedSec % 60)
                        } else "Video + Live Captions",
                        selected = isRecordingVideo,
                        accent = if (isRecordingVideo) GlassColors.AccentCoral else GlassColors.AccentCyan
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(0.9.dp, GlassColors.GlassBorderBright, CircleShape)
                            .clickable(enabled = !isRecordingVideo) {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else CameraSelector.LENS_FACING_BACK
                            }
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, "Flip Camera", tint = Color.White)
                    }
                }

                // Floating Live Glass Captions + Controls
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    val captionText = remember(live.committedWords, live.partialText) {
                        val c = live.committedWords.takeLast(14).toDisplayText()
                        listOf(c, live.partialText).filter { it.isNotBlank() }.joinToString(" ")
                    }
                    if (captionText.isNotBlank() || isRecordingVideo) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.9.dp, GlassColors.GlassBorderBright, RoundedCornerShape(20.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = captionText.ifBlank { "Listening for speech..." },
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 22.sp
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    // Shutter Orb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (isRecordingVideo) listOf(GlassColors.AccentCoral, Color(0xFFE11D48))
                                    else listOf(Color.White.copy(alpha = 0.9f), GlassColors.AccentCyan)
                                )
                            )
                            .border(3.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                            .clickable {
                                val vc = videoCapture ?: return@clickable
                                if (isRecordingVideo) {
                                    activeRecording?.stop()
                                    vm.stopLiveRecording()
                                    val vidFile = currentVideoFile
                                    val dur = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
                                    if (vidFile != null) {
                                        vm.saveVideoTranscript(vidFile.absolutePath, dur)
                                    }
                                    isRecordingVideo = false
                                } else {
                                    val dir = File(context.filesDir, "videos").apply { mkdirs() }
                                    val file = File(dir, "vid_${System.currentTimeMillis()}.mp4")
                                    currentVideoFile = file
                                    startTimeMs = System.currentTimeMillis()
                                    val output = FileOutputOptions.Builder(file).build()
                                    activeRecording = vc.output
                                        .prepareRecording(context, output)
                                        .withAudioEnabled()
                                        .start(ContextCompat.getMainExecutor(context)) { event ->
                                            if (event is VideoRecordEvent.Finalize) {
                                                isRecordingVideo = false
                                            }
                                        }
                                    vm.startLiveRecording(isVideoMode = true)
                                    isRecordingVideo = true
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (isRecordingVideo) Icons.Rounded.Stop else Icons.Rounded.Videocam,
                            contentDescription = "Record Video",
                            tint = if (isRecordingVideo) Color.White else GlassColors.DeepSpace,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}
