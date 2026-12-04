package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.BrandEmeraldDeep
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.AudioGapCutterUiState
import com.example.ui.viewmodel.AudioGapCutterViewModel
import com.example.ui.viewmodel.PreviewAudioMode
import com.example.util.AudioCutPreset
import com.example.util.AudioExportFormat
import com.example.util.MediaSaver
import com.example.util.WaveformBar
import kotlin.math.roundToInt

@Composable
fun AudioGapCutterScreen(
    uiState: AudioGapCutterUiState,
    onBack: () -> Unit,
    onPickAudioUri: (android.net.Uri) -> Unit,
    onApplyPreset: (AudioCutPreset) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onMinGapChange: (Int) -> Unit,
    onPaddingChange: (Int) -> Unit,
    onExportNameChange: (String) -> Unit,
    onSelectFormat: (AudioExportFormat) -> Unit,
    onPreviewModeChange: (PreviewAudioMode) -> Unit,
    onTogglePlayback: () -> Unit,
    onSeekPlayback: (Float) -> Unit,
    onStopPlayback: () -> Unit,
    onExportAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickAudioUri(uri)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopPlayback() }
    }

    fun launchPicker() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        audioPicker.launch(arrayOf("audio/*", "application/octet-stream"))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Top Studio Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onStopPlayback()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("audio_cutter_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Gap Cutter",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "AI ভয়েস গ্যাপ ও নিঃশ্বাস রিমুভার • ১০০% অফলাইন",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (uiState.hasLoadedAudio) {
                    Surface(
                        onClick = { launchPicker() },
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("audio_cutter_change_file_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Pick another audio file",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "ফাইল বদলান",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("audio_cutter_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Audio File Upload / Active File Banner
                item(key = "audio_source_card") {
                    if (!uiState.hasLoadedAudio && !uiState.isLoadingFile) {
                        SaasCard(cornerRadius = 26.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                BrandEmerald.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .padding(horizontal = 20.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDeep))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = "Select audio",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Text(
                                    text = "WAV বা MP3 অডিও ফাইল দিন",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Google AI Studio-র ২–৩ মিনিটের WAV ভয়েস থেকে অটোমেটিক লম্বা গ্যাপ ও নিঃশ্বাস কেটে স্মুথ অডিও বানান—মাত্র কয়েক সেকেন্ডেই।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { launchPicker() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("audio_cutter_pick_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandEmerald,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "অডিও ফাইল সিলেক্ট করুন",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else if (uiState.isLoadingFile) {
                        SaasCard(cornerRadius = 24.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp,
                                    color = BrandEmerald
                                )
                                Column {
                                    Text(
                                        text = uiState.sourceFileName ?: "অডিও লোড হচ্ছে...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = uiState.statusText ?: "অ্যানালাইজ হচ্ছে...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        // Active loaded audio info + Live Waveform + Time Saved Metrics
                        SaasCard(cornerRadius = 24.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(BrandEmerald.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AudioFile,
                                            contentDescription = null,
                                            tint = BrandEmerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = uiState.sourceFileName.orEmpty(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${uiState.sampleRate / 1000} kHz • ${if (uiState.channelCount == 1) "Mono" else "Stereo"} • ${uiState.removedGapCount}টি গ্যাপ ডিটেক্ট হয়েছে",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // 3-Column Metrics Strip
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DurationMetricTile(
                                        label = "আসল দৈর্ঘ্য",
                                        value = AudioGapCutterViewModel.formatMs(uiState.originalDurationMs),
                                        accent = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DurationMetricTile(
                                        label = "কাটার পর",
                                        value = AudioGapCutterViewModel.formatMs(uiState.cleanedDurationMs),
                                        accent = EmeraldSuccess,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DurationMetricTile(
                                        label = "সময় বাঁচল",
                                        value = "-${AudioGapCutterViewModel.formatMs(uiState.savedDurationMs)}",
                                        accent = BrandEmerald,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Visual Waveform Preview Canvas
                                WaveformGapVisualizer(
                                    bars = uiState.waveformBars,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                )

                                // Legend
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LegendDot(color = EmeraldSuccess, label = "রাখা কথা (${uiState.keptSegmentCount} অংশ)")
                                    LegendDot(color = BrandEmerald, label = "কাটা গ্যাপ (${uiState.removedGapCount}টি)")
                                }
                            }
                        }
                    }
                }

                // Error Banner (always visible if error occurs)
                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "error_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ErrorRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            )
                        }
                    }
                }

                // Remaining Studio Sections appear once audio is loaded
                if (uiState.hasLoadedAudio) {
                    // 2. Built-in Before / After Audio Preview Player
                    item(key = "preview_player") {
                        SaasCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PreviewToggleButton(
                                        label = "গ্যাপ কাটা শুনুন",
                                        selected = uiState.previewMode == PreviewAudioMode.CLEANED,
                                        onClick = { onPreviewModeChange(PreviewAudioMode.CLEANED) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("preview_cleaned_tab")
                                    )
                                    PreviewToggleButton(
                                        label = "আসল অডিও শুনুন",
                                        selected = uiState.previewMode == PreviewAudioMode.ORIGINAL,
                                        onClick = { onPreviewModeChange(PreviewAudioMode.ORIGINAL) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("preview_original_tab")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onTogglePlayback()
                                        },
                                        shape = CircleShape,
                                        color = BrandEmerald,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .testTag("audio_cutter_play_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (uiState.isPreparingPreview) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    strokeWidth = 2.4.dp,
                                                    color = Color.White
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (uiState.isPlaying) "Pause preview" else "Play preview",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        val duration = uiState.playbackDurationMs.coerceAtLeast(1L)
                                        val progress = (uiState.playbackPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                                        Slider(
                                            value = progress,
                                            onValueChange = onSeekPlayback,
                                            colors = SliderDefaults.colors(
                                                thumbColor = BrandEmerald,
                                                activeTrackColor = BrandEmerald
                                            )
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = AudioGapCutterViewModel.formatMs(uiState.playbackPositionMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = AudioGapCutterViewModel.formatMs(uiState.playbackDurationMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Smart Presets & Precision Sliders
                    item(key = "gap_tuning_controls") {
                        SaasCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = BrandAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "গ্যাপ কাটার সেটিংস (প্রিসেট ও কন্ট্রোল)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                // 3 Presets Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AudioCutPreset.entries.forEach { preset ->
                                        val selected = uiState.selectedPreset == preset
                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onApplyPreset(preset)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("preset_${preset.name}"),
                                            shape = RoundedCornerShape(13.dp),
                                            color = if (selected) {
                                                BrandAmber.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) BrandAmber else MaterialTheme.colorScheme.outlineVariant
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = preset.bengaliName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) BrandAmber else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${preset.minGapMs}ms • ${preset.thresholdDb.toInt()}dB",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                // Slider 1: Silence/Breath Sensitivity (dB)
                                TuningSliderRow(
                                    title = "নিঃশ্বাস ও গ্যাপ সেনসিটিভিটি",
                                    valueLabel = "${uiState.thresholdDb.roundToInt()} dB",
                                    helper = "বেশি (ডানে) নিলে হালকা নিঃশ্বাসও কেটে যাবে",
                                    value = uiState.thresholdDb,
                                    valueRange = -48f..-22f,
                                    onValueChange = onThresholdChange
                                )

                                // Slider 2: Minimum Gap Duration (ms)
                                TuningSliderRow(
                                    title = "কতটুকু গ্যাপ কাটবেন (Min Gap)",
                                    valueLabel = String.format("%.2f সে.", uiState.minGapMs / 1000f),
                                    helper = "এর চেয়ে ছোট ন্যাচারাল বিরতি অক্ষুণ্ণ থাকবে",
                                    value = uiState.minGapMs.toFloat(),
                                    valueRange = 150f..1000f,
                                    onValueChange = { onMinGapChange((it / 10f).roundToInt() * 10) }
                                )

                                // Slider 3: Speech Safety Cushion (ms)
                                TuningSliderRow(
                                    title = "কথার আগে-পরে সেফটি প্যাডিং",
                                    valueLabel = "${uiState.paddingMs} ms",
                                    helper = "শব্দের শুরু ও শেষ মসৃণ রাখতে সাহায্য করে",
                                    value = uiState.paddingMs.toFloat(),
                                    valueRange = 25f..150f,
                                    onValueChange = { onPaddingChange((it / 5f).roundToInt() * 5) }
                                )
                            }
                        }
                    }

                    // 4. Custom Filename, Format Picker & Export to Downloads/UniqueDL
                    item(key = "export_card") {
                        SaasCard(cornerRadius = 24.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCut,
                                        contentDescription = null,
                                        tint = BrandEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "নতুন নাম দিয়ে এক্সপোর্ট করুন",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                OutlinedTextField(
                                    value = uiState.exportBaseName,
                                    onValueChange = onExportNameChange,
                                    label = { Text("ফাইলের নতুন নাম") },
                                    suffix = { Text(".${uiState.exportFormat.extension}") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("audio_cutter_filename_input"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary
                                    )
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AudioExportFormat.entries.forEach { format ->
                                        val selected = uiState.exportFormat == format
                                        Surface(
                                            onClick = { onSelectFormat(format) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("format_${format.name}"),
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = format.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                                Text(
                                                    text = format.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onExportAudio()
                                    },
                                    enabled = !uiState.isExporting && !uiState.isAnalyzing,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("audio_cutter_export_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandEmerald,
                                        contentColor = Color.White
                                    )
                                ) {
                                    if (uiState.isExporting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = uiState.statusText ?: "এক্সপোর্ট হচ্ছে...",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Downloads ফোল্ডারে সেভ করুন",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Export Success Banner + Direct Share Button
                                if (!uiState.successMessage.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = EmeraldSuccess.copy(alpha = 0.13f),
                                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = EmeraldSuccess,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = uiState.successMessage,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            val exportedUri = uiState.lastExportedUri
                                            if (exportedUri != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        MediaSaver.shareAudioUri(
                                                            context = context,
                                                            uri = exportedUri,
                                                            mimeType = uiState.lastExportedMime ?: "audio/*"
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(44.dp)
                                                        .testTag("audio_cutter_share_button"),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Share,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = "শেয়ার / ভিডিও এডিটরে পাঠান",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveformGapVisualizer(
    bars: List<WaveformBar>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val slotW = size.width / count
            val barW = (slotW * 0.62f).coerceAtLeast(2f)
            val centerY = size.height / 2f

            bars.forEachIndexed { i, bar ->
                val x = i * slotW + (slotW - barW) / 2f
                val barH = (bar.amplitude * size.height * 0.92f).coerceAtLeast(6f)
                val top = centerY - barH / 2f
                if (!bar.isKept) {
                    // Subtle red shaded backdrop behind cut gap regions
                    drawRect(
                        color = BrandEmerald.copy(alpha = 0.14f),
                        topLeft = Offset(i * slotW, 0f),
                        size = Size(slotW, size.height)
                    )
                }
                drawRoundRect(
                    color = if (bar.isKept) EmeraldSuccess else BrandEmerald.copy(alpha = 0.78f),
                    topLeft = Offset(x, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}

@Composable
private fun DurationMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PreviewToggleButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TuningSliderRow(
    title: String,
    valueLabel: String,
    helper: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = BrandEmerald,
                activeTrackColor = BrandEmerald
            )
        )
        Text(
            text = helper,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
