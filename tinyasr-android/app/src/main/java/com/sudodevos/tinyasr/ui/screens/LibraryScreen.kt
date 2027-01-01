package com.sudodevos.tinyasr.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.sudodevos.tinyasr.core.data.ExportFormat
import com.sudodevos.tinyasr.core.data.ExportManager
import com.sudodevos.tinyasr.core.data.TranscriptEntity
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.GlassCard
import com.sudodevos.tinyasr.ui.components.GlassPill
import com.sudodevos.tinyasr.ui.theme.GlassColors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(vm: TinyAsrViewModel) {
    val items by vm.transcripts.collectAsState()
    val pendingDetailId by vm.pendingDetailId.collectAsState()
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<TranscriptEntity?>(null) }

    LaunchedEffect(pendingDetailId, items) {
        if (pendingDetailId != null) {
            selected = items.firstOrNull { it.id == pendingDetailId }
            vm.openTranscriptDetail(null)
        }
    }

    if (selected != null) {
        TranscriptDetailView(
            entity = selected!!,
            vm = vm,
            onBack = { selected = null },
            onDelete = {
                vm.deleteTranscript(selected!!)
                selected = null
            }
        )
        return
    }

    val filtered = remember(items, search) {
        if (search.isBlank()) items
        else items.filter {
            it.title.contains(search, ignoreCase = true) ||
                it.text.contains(search, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 104.dp)
    ) {
        Text(
            text = "Library",
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.8).sp,
            color = GlassColors.TextPrimary
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = GlassColors.TextSecondary) },
            placeholder = { Text("Search transcripts...", color = GlassColors.TextTertiary) },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = GlassColors.GlassFill,
                unfocusedContainerColor = GlassColors.GlassFillSubtle,
                focusedBorderColor = GlassColors.AccentCyan,
                unfocusedBorderColor = GlassColors.GlassBorderMid,
                focusedTextColor = GlassColors.TextPrimary,
                unfocusedTextColor = GlassColors.TextPrimary
            )
        )
        Spacer(Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            GlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                ) {
                    Icon(Icons.Rounded.History, null, tint = GlassColors.TextTertiary, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No transcripts yet", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = GlassColors.TextPrimary)
                    Text("Record live audio, video, or import a file to see it here.", fontSize = 13.sp, color = GlassColors.TextSecondary)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filtered, key = { it.id }) { entity ->
                    GlassCard(
                        cornerRadius = 24.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = entity }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val icon = when (entity.sourceType) {
                                        "VIDEO" -> Icons.Rounded.Videocam
                                        "IMPORT" -> Icons.Rounded.AudioFile
                                        else -> Icons.Rounded.Mic
                                    }
                                    Icon(icon, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = entity.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GlassColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = entity.language.uppercase(Locale.ROOT),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GlassColors.AccentMint
                                )
                            }
                            Text(
                                text = entity.text,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = GlassColors.TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entity.createdAt))
                            val durSec = (entity.durationMs / 1000L).toInt()
                            Text(
                                text = "$dateStr · ${durSec / 60}m ${durSec % 60}s" +
                                    if (entity.rtfSpeed > 0.1f) String.format(Locale.US, " · %.1f× RT", entity.rtfSpeed) else "",
                                fontSize = 11.5.sp,
                                color = GlassColors.TextTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranscriptDetailView(
    entity: TranscriptEntity,
    vm: TinyAsrViewModel,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val words = remember(entity.wordsJson) { vm.parseWords(entity) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }

    val hasPlayableMedia = remember(entity.mediaPath) {
        val p = entity.mediaPath
        !p.isNullOrBlank() && (p.startsWith("content://") || File(p).exists())
    }

    val player = remember(entity.mediaPath) {
        if (hasPlayableMedia) {
            ExoPlayer.Builder(context).build().apply {
                val uri = if (entity.mediaPath!!.startsWith("content://")) {
                    android.net.Uri.parse(entity.mediaPath)
                } else {
                    android.net.Uri.fromFile(File(entity.mediaPath))
                }
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
            }
        } else null
    }

    LaunchedEffect(player, isPlaying) {
        while (player != null && isPlaying) {
            currentPosMs = player.currentPosition
            if (!player.isPlaying) isPlaying = false
            delay(80L)
        }
    }

    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = GlassColors.TextPrimary)
                Spacer(Modifier.width(8.dp))
                Text(entity.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = GlassColors.TextPrimary, maxLines = 1)
            }
            Icon(
                Icons.Rounded.Delete,
                "Delete",
                tint = GlassColors.AccentCoral,
                modifier = Modifier.clickable { onDelete() }
            )
        }

        // Export Action Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPill(
                label = "Copy",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(entity.title, entity.text))
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            )
            ExportFormat.entries.forEach { fmt ->
                GlassPill(
                    label = fmt.ext.uppercase(Locale.ROOT),
                    icon = Icons.Rounded.Share,
                    selected = fmt == ExportFormat.SRT,
                    onClick = { ExportManager.shareExport(context, entity, words, fmt) }
                )
            }
        }

        // Playback Bar if media exists
        if (player != null) {
            GlassCard(cornerRadius = 22.dp, elevated = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    GlassPill(
                        label = if (isPlaying) "Pause" else "Play Recording",
                        icon = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        selected = true,
                        onClick = {
                            if (player.isPlaying) {
                                player.pause()
                                isPlaying = false
                            } else {
                                player.play()
                                isPlaying = true
                            }
                        }
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", (currentPosMs / 1000L) / 60, (currentPosMs / 1000L) % 60),
                        fontSize = 13.sp,
                        color = GlassColors.TextSecondary
                    )
                }
            }
        }

        // Interactive Karaoke Word-Timestamp Transcript
        GlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = if (player != null) "Tap any word to jump playback" else "Transcript",
                    fontSize = 11.5.sp,
                    color = GlassColors.TextTertiary
                )
                Spacer(Modifier.height(10.dp))
                if (words.isEmpty()) {
                    Text(entity.text, fontSize = 16.sp, lineHeight = 25.sp, color = GlassColors.TextPrimary)
                } else {
                    val curSec = currentPosMs / 1000.0
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        words.forEach { w ->
                            if (w.text == "\n" || w.text == "\n\n") {
                                Spacer(Modifier.fillMaxWidth().height(6.dp))
                            } else {
                                val active = player != null && curSec >= w.start && curSec <= w.end + 0.1
                                Text(
                                    text = w.text,
                                    fontSize = 16.sp,
                                    color = if (active) GlassColors.DeepSpace else GlassColors.TextPrimary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) GlassColors.AccentCyan else GlassColors.GlassFillSubtle.copy(alpha = 0f))
                                        .clickable(enabled = player != null) {
                                            player?.seekTo((w.start * 1000.0).toLong())
                                            currentPosMs = (w.start * 1000.0).toLong()
                                        }
                                        .padding(horizontal = 2.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
