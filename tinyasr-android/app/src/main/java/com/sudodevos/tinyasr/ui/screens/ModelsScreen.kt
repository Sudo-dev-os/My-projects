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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudodevos.tinyasr.core.engine.DownloadState
import com.sudodevos.tinyasr.core.engine.ModelCatalog
import com.sudodevos.tinyasr.core.engine.ModelPack
import com.sudodevos.tinyasr.ui.TinyAsrViewModel
import com.sudodevos.tinyasr.ui.components.GlassCard
import com.sudodevos.tinyasr.ui.components.GlassPill
import com.sudodevos.tinyasr.ui.theme.GlassColors

@Composable
fun ModelsScreen(vm: TinyAsrViewModel) {
    val states by vm.modelStates.collectAsState()
    val selectedLang by vm.selectedLanguage.collectAsState()
    var filter by remember { mutableStateOf("") }

    val localImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importLocalModel(uri)
    }

    val filteredSpeech = remember(filter) {
        if (filter.isBlank()) ModelCatalog.speechPacks
        else ModelCatalog.speechPacks.filter { pack ->
            pack.primaryLabel().contains(filter, ignoreCase = true) ||
                pack.languages.any { it.contains(filter, ignoreCase = true) } ||
                pack.region.contains(filter, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 104.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Models",
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp,
                color = GlassColors.TextPrimary
            )
            GlassPill(
                label = "Import .tzf",
                icon = Icons.Rounded.FolderOpen,
                onClick = { localImport.launch(arrayOf("*/*")) }
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "35 quantized INT4 packs covering 75 languages · ~34 MB each",
            fontSize = 12.5.sp,
            color = GlassColors.TextSecondary
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("Filter language (English, Hindi, Arabic...)", color = GlassColors.TextTertiary) },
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
        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val allCoreReady = ModelCatalog.coreComponents.all { states[it.id] is DownloadState.Ready }
                GlassCard(cornerRadius = 22.dp, tint = GlassColors.AuroraIndigo, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Memory, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Core AI Modules", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = GlassColors.TextPrimary)
                            }
                            Text("Silero VAD + TinyLID + TinyPAR (~7 MB)", fontSize = 12.sp, color = GlassColors.TextSecondary)
                        }
                        GlassPill(
                            label = if (allCoreReady) "Ready" else "Install All",
                            icon = if (allCoreReady) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                            selected = allCoreReady,
                            accent = GlassColors.AccentMint,
                            onClick = { if (!allCoreReady) vm.downloadCoreBundle() }
                        )
                    }
                }
            }

            items(filteredSpeech, key = { it.id }) { pack ->
                ModelPackRow(
                    pack = pack,
                    state = states[pack.id] ?: DownloadState.Idle,
                    isActiveLang = pack.languages.any { it.equals(selectedLang, ignoreCase = true) },
                    onDownload = { vm.downloadPack(pack) },
                    onDelete = { vm.deletePack(pack) },
                    onSelectLang = { lang ->
                        vm.selectLanguage(lang)
                        vm.setTab("live")
                    }
                )
            }
        }
    }
}

@Composable
private fun ModelPackRow(
    pack: ModelPack,
    state: DownloadState,
    isActiveLang: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onSelectLang: (String) -> Unit
) {
    GlassCard(
        cornerRadius = 22.dp,
        elevated = isActiveLang,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = state is DownloadState.Ready) {
                onSelectLang(pack.languages.first())
            }
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pack.primaryLabel(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GlassColors.TextPrimary
                    )
                    Text(
                        text = "${pack.region} · ~${pack.approxSizeMb} MB",
                        fontSize = 12.sp,
                        color = GlassColors.TextSecondary
                    )
                }

                when (state) {
                    is DownloadState.Ready -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPill(
                                label = if (isActiveLang) "Active" else "Use",
                                icon = Icons.Rounded.CheckCircle,
                                selected = isActiveLang,
                                accent = GlassColors.AccentMint,
                                onClick = { onSelectLang(pack.languages.first()) }
                            )
                            Icon(
                                Icons.Rounded.Delete,
                                "Delete",
                                tint = GlassColors.TextTertiary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onDelete() }
                            )
                        }
                    }
                    is DownloadState.Downloading -> {
                        Text(
                            text = "${(state.progress * 100).toInt()}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GlassColors.AccentCyan
                        )
                    }
                    is DownloadState.Error -> {
                        GlassPill(
                            label = "Retry",
                            icon = Icons.Rounded.Download,
                            accent = GlassColors.AccentCoral,
                            selected = true,
                            onClick = onDownload
                        )
                    }
                    DownloadState.Idle -> {
                        GlassPill(
                            label = "Get",
                            icon = Icons.Rounded.Download,
                            onClick = onDownload
                        )
                    }
                }
            }

            if (state is DownloadState.Downloading) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = GlassColors.AccentCyan,
                    trackColor = GlassColors.GlassFillElevated,
                    strokeCap = StrokeCap.Round
                )
            }
            if (state is DownloadState.Error) {
                Text(state.message, fontSize = 11.5.sp, color = GlassColors.AccentCoral)
            }
        }
    }
}
