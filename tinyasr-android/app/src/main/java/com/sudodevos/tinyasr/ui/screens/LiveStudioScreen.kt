package com.sudodevos.tinyasr.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sudodevos.tinyasr.core.engine.ModelCatalog
import com.sudodevos.tinyasr.core.engine.toDisplayText
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.GlassCard
import com.sudodevos.tinyasr.ui.components.GlassPill
import com.sudodevos.tinyasr.ui.components.GlassWaveform
import com.sudodevos.tinyasr.ui.theme.GlassColors
import java.util.Locale

@Composable
fun LiveStudioScreen(vm: TinyAsrViewModel) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val live by vm.live.collectAsState()
    val settings by vm.settings.collectAsState()
    val selectedLang by vm.selectedLanguage.collectAsState()
    val bigCores by vm.bigCores.collectAsState()

    var showContextDrawer by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startLiveRecording(isVideoMode = false)
    }

    val committedText = remember(live.committedWords) { live.committedWords.toDisplayText() }
    val scrollState = rememberScrollState()

    val pulseTransition = rememberInfiniteTransition(label = "orb")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 104.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "TinyASR",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.8).sp,
                    color = GlassColors.TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = GlassColors.AccentMint,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (bigCores > 0) "On-Device · $bigCores Big Cores" else "100% On-Device · Rust SIMD",
                        fontSize = 12.sp,
                        color = GlassColors.TextSecondary
                    )
                }
            }
            if (live.rtfSpeed > 0.1) {
                GlassPill(
                    label = String.format(Locale.US, "%.1f× RT", live.rtfSpeed),
                    icon = Icons.Rounded.Bolt,
                    selected = true,
                    accent = GlassColors.AccentMint
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Quick Control Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPill(
                label = ModelCatalog.langDisplayName(selectedLang),
                icon = Icons.Rounded.Language,
                selected = true,
                onClick = { vm.setTab("models") }
            )
            GlassPill(
                label = if (settings.beamWidth == 1) "Fast (Greedy)" else "Best (Beam 4)",
                icon = Icons.Rounded.Bolt,
                selected = settings.beamWidth == 4,
                accent = GlassColors.AuroraViolet,
                onClick = { vm.updateBeamWidth(if (settings.beamWidth == 4) 1 else 4) }
            )
            GlassPill(
                label = "Context Bias",
                icon = Icons.Rounded.Tune,
                selected = showContextDrawer || settings.contextBias.isActive,
                accent = GlassColors.AccentAmber,
                onClick = { showContextDrawer = !showContextDrawer }
            )
        }

        // Expandable Context Biasing Glass Card
        AnimatedVisibility(visible = showContextDrawer) {
            GlassCard(
                cornerRadius = 22.dp,
                tint = GlassColors.AuroraViolet,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = GlassColors.AccentAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Vocabulary & Context Biasing", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GlassColors.TextPrimary)
                    }
                    val bias = settings.contextBias
                    OutlinedTextField(
                        value = bias.title,
                        onValueChange = { vm.updateContextBias(bias.copy(title = it)) },
                        placeholder = { Text("Names, brands, jargon (highest priority)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GlassColors.AccentCyan,
                            unfocusedBorderColor = GlassColors.GlassBorderMid,
                            focusedTextColor = GlassColors.TextPrimary,
                            unfocusedTextColor = GlassColors.TextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = bias.description,
                        onValueChange = { vm.updateContextBias(bias.copy(description = it)) },
                        placeholder = { Text("Topic / description (optional)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GlassColors.AccentCyan,
                            unfocusedBorderColor = GlassColors.GlassBorderMid,
                            focusedTextColor = GlassColors.TextPrimary,
                            unfocusedTextColor = GlassColors.TextPrimary
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Boost: ${String.format(Locale.US, "%.1f", bias.score)}", fontSize = 12.sp, color = GlassColors.TextSecondary)
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = bias.score,
                            onValueChange = { vm.updateContextBias(bias.copy(score = it)) },
                            valueRange = 0.5f..3.0f,
                            colors = SliderDefaults.colors(thumbColor = GlassColors.AccentCyan, activeTrackColor = GlassColors.AccentCyan),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Live Glass Transcript Canvas
        GlassCard(
            cornerRadius = 28.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        live.isPaused -> GlassColors.AccentAmber
                                        live.isRecording -> GlassColors.AccentCoral
                                        else -> GlassColors.AccentMint
                                    }
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (live.isRecording) {
                                String.format(Locale.US, "%02d:%02d · %s", live.elapsedSec / 60, live.elapsedSec % 60, live.statusMessage)
                            } else {
                                live.statusMessage
                            },
                            fontSize = 12.5.sp,
                            color = GlassColors.TextSecondary
                        )
                    }
                    if (committedText.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy transcript",
                            tint = GlassColors.TextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("TinyASR Transcript", committedText))
                                    Toast.makeText(context, "Copied transcript", Toast.LENGTH_SHORT).show()
                                }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                ) {
                    if (committedText.isBlank() && live.partialText.isBlank()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = GlassColors.TextTertiary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = live.error ?: "Tap the glass orb to start real-time\non-device transcription",
                                color = if (live.error != null) GlassColors.AccentCoral else GlassColors.TextSecondary,
                                fontSize = 15.sp,
                                lineHeight = 22.sp
                            )
                        }
                    } else {
                        Text(
                            text = buildAnnotatedString {
                                if (committedText.isNotBlank()) {
                                    withStyle(SpanStyle(color = GlassColors.TextPrimary, fontWeight = FontWeight.Normal)) {
                                        append(committedText)
                                    }
                                    if (live.partialText.isNotBlank()) append(" ")
                                }
                                if (live.partialText.isNotBlank()) {
                                    withStyle(SpanStyle(color = GlassColors.AccentCyan.copy(alpha = 0.85f))) {
                                        append(live.partialText)
                                    }
                                }
                            },
                            fontSize = 19.sp,
                            lineHeight = 29.sp
                        )
                    }
                }

                // End-of-turn confidence indicator
                if (live.isRecording && live.eouProbability > 0.01) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            null,
                            tint = if (live.eouProbability > 0.5) GlassColors.AccentMint else GlassColors.TextTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "End-of-turn ${(live.eouProbability * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            color = GlassColors.TextTertiary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Bottom Glass Recording Deck
        GlassCard(
            cornerRadius = 30.dp,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                GlassWaveform(
                    amplitudes = live.amplitudes,
                    isRecording = live.isRecording && !live.isPaused,
                    accent = if (live.isRecording) GlassColors.AccentCoral else GlassColors.AccentCyan,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (live.isRecording) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(GlassColors.GlassFillElevated)
                                .border(1.dp, GlassColors.GlassBorderBright, CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.togglePauseLive()
                                }
                        ) {
                            Icon(
                                imageVector = if (live.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = "Pause/Resume",
                                tint = GlassColors.TextPrimary
                            )
                        }
                    }

                    // Primary Liquid Glass Orb Button
                    Box(contentAlignment = Alignment.Center) {
                        if (live.isRecording && !live.isPaused) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(GlassColors.AccentCoral.copy(alpha = 0.25f))
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        if (live.isRecording) {
                                            listOf(GlassColors.AccentCoral, Color(0xFFE11D48))
                                        } else {
                                            listOf(GlassColors.AccentCyan, GlassColors.AuroraIndigo)
                                        }
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (live.isRecording) {
                                        vm.stopLiveRecording()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            vm.startLiveRecording(isVideoMode = false)
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                        ) {
                            Icon(
                                imageVector = if (live.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (live.isRecording) "Stop" else "Start",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
