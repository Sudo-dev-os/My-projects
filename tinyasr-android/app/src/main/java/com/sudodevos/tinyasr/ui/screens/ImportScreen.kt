package com.sudodevos.tinyasr.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sudodevos.tinyasr.core.engine.toDisplayText
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.GlassCard
import com.sudodevos.tinyasr.ui.components.GlassPill
import com.sudodevos.tinyasr.ui.theme.GlassColors
import java.util.Locale

@Composable
fun ImportScreen(vm: TinyAsrViewModel) {
    val state by vm.importState.collectAsState()
    val settings by vm.settings.collectAsState()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.transcribeMediaUri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Import Media",
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.8).sp,
            color = GlassColors.TextPrimary
        )
        Text(
            text = "Transcribe MP3, WAV, M4A, OGG, FLAC, MP4, MKV, MOV, or WebM locally with bounded ~3 MiB RAM.",
            fontSize = 13.5.sp,
            color = GlassColors.TextSecondary
        )

        // Glass Drop Card
        GlassCard(
            cornerRadius = 28.dp,
            tint = GlassColors.AuroraIndigo,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.isProcessing) {
                    picker.launch(arrayOf("audio/*", "video/*"))
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp, horizontal = 20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = GlassColors.AccentCyan,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (state.isProcessing) "Processing ${state.fileName}" else "Choose Audio or Video File",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "You can also Share directly from WhatsApp, Telegram, or Files",
                    fontSize = 12.5.sp,
                    color = GlassColors.TextSecondary
                )
            }
        }

        // Auto Language Detection toggle
        GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = GlassColors.AccentAmber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Auto-detect language (TinyLID)", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = GlassColors.TextPrimary)
                        Text("Uses Silero VAD to ignore music & noise", fontSize = 12.sp, color = GlassColors.TextSecondary)
                    }
                }
                Switch(
                    checked = settings.autoDetectLanguage,
                    onCheckedChange = { vm.updateAutoDetect(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = GlassColors.AccentCyan)
                )
            }
        }

        // Live Progress & Preview
        if (state.isProcessing || state.progress > 0f || state.error != null) {
            GlassCard(cornerRadius = 24.dp, elevated = true, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AudioFile, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(state.status, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = GlassColors.TextPrimary)
                        }
                        if (state.rtfSpeed > 0.1) {
                            GlassPill(
                                label = String.format(Locale.US, "%.1f× RT", state.rtfSpeed),
                                icon = Icons.Rounded.Bolt,
                                selected = true,
                                accent = GlassColors.AccentMint
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = GlassColors.AccentCyan,
                        trackColor = GlassColors.GlassFillElevated,
                        strokeCap = StrokeCap.Round
                    )

                    if (state.totalSeconds > 0f) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%02d:%02d / %02d:%02d (%d%%)",
                                state.decodedSeconds.toInt() / 60,
                                state.decodedSeconds.toInt() % 60,
                                state.totalSeconds.toInt() / 60,
                                state.totalSeconds.toInt() % 60,
                                (state.progress * 100).toInt()
                            ),
                            fontSize = 12.sp,
                            color = GlassColors.TextSecondary
                        )
                    }

                    if (state.error != null) {
                        Text(state.error!!, fontSize = 13.sp, color = GlassColors.AccentCoral)
                    }

                    val preview = state.previewWords.toDisplayText()
                    if (preview.isNotBlank()) {
                        Text(
                            text = preview.take(600) + if (preview.length > 600) "..." else "",
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = GlassColors.TextPrimary
                        )
                    }

                    if (state.lastSavedTranscriptId != null && !state.isProcessing) {
                        GlassPill(
                            label = "Open Full Transcript",
                            icon = Icons.Rounded.OpenInNew,
                            selected = true,
                            accent = GlassColors.AccentMint,
                            onClick = {
                                vm.openTranscriptDetail(state.lastSavedTranscriptId)
                                vm.setTab("library")
                            }
                        )
                    }
                }
            }
        }
    }
}
