package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandCrimsonDeep
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.ScriptSplitterUiState
import com.example.util.CutQuality
import com.example.util.NotepadSpacingStyle
import com.example.util.PartHeaderStyle
import com.example.util.ScriptPartItem
import com.example.util.ScriptSplitterEngine
import com.example.util.VoicePacePreset

@Composable
fun ScriptSplitterScreen(
    uiState: ScriptSplitterUiState,
    onBack: () -> Unit,
    onRawScriptChange: (String) -> Unit,
    onPasteAndSplit: () -> Unit,
    onClearAll: () -> Unit,
    onSplitOffline: () -> Unit,
    onOptimizeWithAi: () -> Unit,
    onSelectPace: (VoicePacePreset) -> Unit,
    onSelectTargetWords: (Int) -> Unit,
    onSelectMaxWords: (Int) -> Unit,
    onSelectSpacingStyle: (NotepadSpacingStyle) -> Unit,
    onSelectHeaderStyle: (PartHeaderStyle) -> Unit,
    onToggleIncludeDuration: (Boolean) -> Unit,
    onCustomCueWordsChange: (String) -> Unit,
    onNudgePartBoundary: (Int, Int) -> Unit,
    onTogglePartDone: (Int) -> Unit,
    onCopyPart: (ScriptPartItem) -> Unit,
    onCopyAllForNotepad: () -> Unit,
    onShareAllForNotepad: () -> Unit,
    onSaveTxtToDownloads: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showNotepadPreview by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 1. Studio Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("script_splitter_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voice Script Splitter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "২–২.৫ মি. স্মার্ট সিন-কাট • নোটপ্যাড কপি",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (showSettings) BrandCrimson.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (showSettings) BrandCrimson.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSettings = !showSettings
                            }
                            .testTag("script_splitter_settings_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Settings",
                                tint = if (showSettings) BrandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "সেটিংস",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showSettings) BrandCrimson else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        }

        // 2. Main Scrollable Workspace
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Error banner
            if (!uiState.errorMessage.isNullOrBlank()) {
                item(key = "error_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ErrorRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = ErrorRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Settings Panel
            item(key = "settings_panel") {
                AnimatedVisibility(
                    visible = showSettings,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ScriptSplitterSettingsCard(
                        uiState = uiState,
                        onSelectPace = onSelectPace,
                        onSelectTargetWords = onSelectTargetWords,
                        onSelectMaxWords = onSelectMaxWords,
                        onSelectSpacingStyle = onSelectSpacingStyle,
                        onSelectHeaderStyle = onSelectHeaderStyle,
                        onToggleIncludeDuration = onToggleIncludeDuration,
                        onCustomCueWordsChange = onCustomCueWordsChange
                    )
                }
            }

            // Script Input Card
            item(key = "script_input_card") {
                ScriptInputCard(
                    uiState = uiState,
                    onRawScriptChange = onRawScriptChange,
                    onPasteAndSplit = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPasteAndSplit()
                    },
                    onClearAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClearAll()
                    },
                    onSplitOffline = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSplitOffline()
                    },
                    onOptimizeWithAi = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOptimizeWithAi()
                    }
                )
            }

            // Status Banner
            if (!uiState.statusMessage.isNullOrBlank()) {
                item(key = "status_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldSuccess.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isAiOptimizing) Icons.Rounded.AutoAwesome else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Notepad 1-Tap Copy & Export Hub (shown when parts exist)
            if (uiState.parts.isNotEmpty()) {
                item(key = "notepad_export_hub") {
                    NotepadExportHubCard(
                        uiState = uiState,
                        showNotepadPreview = showNotepadPreview,
                        onTogglePreview = { showNotepadPreview = !showNotepadPreview },
                        onCopyAll = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCopyAllForNotepad()
                        },
                        onSaveTxt = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSaveTxtToDownloads()
                        },
                        onShareAll = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShareAllForNotepad()
                        }
                    )
                }

                // Section Header for Part Cards
                item(key = "parts_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ভাগ করা পার্টসমূহ (${ScriptSplitterEngine.toBengaliDigits(uiState.parts.size)} পার্ট)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "মোট ${uiState.totalWords} শব্দ • ~${ScriptSplitterEngine.formatDurationMmSs(uiState.totalEstimatedSeconds)} • প্রতি পার্ট ~${uiState.targetWordsPerPart}–${uiState.maxAllowedWords} শব্দ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = EmeraldSuccess.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${ScriptSplitterEngine.toBengaliDigits(uiState.completedPartsCount)}/${ScriptSplitterEngine.toBengaliDigits(uiState.parts.size)} সম্পন্ন",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Individual Smart Part Cards
                items(
                    items = uiState.parts,
                    key = { "part_${it.partNumber}_${it.startSentenceIndex}" }
                ) { part ->
                    ScriptPartCard(
                        part = part,
                        isCopied = uiState.lastCopiedPartNumber == part.partNumber,
                        canNudgeEarlier = part.partNumber >= 2 &&
                            (uiState.parts.getOrNull(part.partNumber - 2)?.let { prev ->
                                (prev.endSentenceIndexExclusive - prev.startSentenceIndex) > 1
                            } == true),
                        canNudgeLater = part.partNumber >= 2 &&
                            (part.endSentenceIndexExclusive - part.startSentenceIndex) > 1,
                        onCopy = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopyPart(part)
                        },
                        onToggleDone = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTogglePartDone(part.partNumber)
                        },
                        onNudgeEarlier = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNudgePartBoundary(part.partNumber, -1)
                        },
                        onNudgeLater = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNudgePartBoundary(part.partNumber, +1)
                        }
                    )
                }
            } else {
                // Helpful empty-state guide explaining how the transition cutting protects AI TTS continuity
                item(key = "empty_guide") {
                    EmptyScriptGuideCard()
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ScriptInputCard(
    uiState: ScriptSplitterUiState,
    onRawScriptChange: (String) -> Unit,
    onPasteAndSplit: () -> Unit,
    onClearAll: () -> Unit,
    onSplitOffline: () -> Unit,
    onOptimizeWithAi: () -> Unit
) {
    SaasCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "সম্পূর্ণ বাংলা স্ক্রিপ্ট দিন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (uiState.totalWords > 0) {
                            "${uiState.totalWords} শব্দ • আনুমানিক ${ScriptSplitterEngine.formatDurationMmSs(uiState.totalEstimatedSeconds)} অডিও"
                        } else {
                            "পুরো মুভি এক্সপ্লানেশন স্ক্রিপ্ট পেস্ট করুন"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandCrimson.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPasteAndSplit)
                            .testTag("script_paste_and_split_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste script",
                                tint = BrandCrimson,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Paste",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BrandCrimson
                            )
                        }
                    }
                    if (uiState.rawScript.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onClearAll)
                                .testTag("script_clear_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Clear script",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.rawScript,
                onValueChange = onRawScriptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 130.dp, max = 220.dp)
                    .testTag("script_raw_input"),
                placeholder = {
                    Text(
                        text = "এখানে আপনার সম্পূর্ণ বাংলা মুভি এক্সপ্লানেশন স্ক্রিপ্ট পেস্ট করুন...\n\nঅ্যাপটি নিজেই 'এরপর', 'কিছুক্ষণ পর', 'অন্যদিকে', 'পরের দিন', 'হঠাৎ' ইত্যাদি দৃশ্য-পরিবর্তনের শব্দ খুঁজে ২:০০ থেকে ২:৪০ মিনিটের মধ্যে স্মুথ পার্ট করে দেবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandCrimson,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            // Primary Split + Optional AI Scene-Cut Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSplitOffline,
                    enabled = uiState.rawScript.isNotBlank() && !uiState.isAiOptimizing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandCrimson,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 48.dp)
                        .testTag("script_split_offline_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Splitscreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "২ মি. স্মার্ট ভাগ করুন",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOptimizeWithAi,
                    enabled = uiState.rawScript.isNotBlank() && !uiState.isAiOptimizing,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = BrandAmber
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .heightIn(min = 48.dp)
                        .testTag("script_split_ai_btn")
                ) {
                    if (uiState.isAiOptimizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = BrandAmber
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (uiState.isAiOptimizing) "খুঁজছে..." else "AI সিন-কাট",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun NotepadExportHubCard(
    uiState: ScriptSplitterUiState,
    showNotepadPreview: Boolean,
    onTogglePreview: () -> Unit,
    onCopyAll: () -> Unit,
    onSaveTxt: () -> Unit,
    onShareAll: () -> Unit
) {
    SaasCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            EmeraldSuccess.copy(alpha = 0.12f),
                            BrandCrimson.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "নোটপ্যাড-রেডি সম্পূর্ণ আউটপুট",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${uiState.headerStyle.sample} • প্রতি পার্টের মাঝে ${uiState.spacingStyle.labelBn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.isAiOptimized) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = BrandAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "AI সিন-কাট",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Big 1-Tap Copy All for Notepad CTA
            Button(
                onClick = onCopyAll,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.copiedAllSuccess) EmeraldSuccess else BrandCrimsonDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("script_copy_all_notepad_btn")
            ) {
                Icon(
                    imageVector = if (uiState.copiedAllSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.copiedAllSuccess) {
                        "কপি হয়েছে! এখন Notepad-এ Paste করুন"
                    } else {
                        "সম্পূর্ণটা নোটপ্যাডের জন্য কপি করুন (${ScriptSplitterEngine.toBengaliDigits(uiState.parts.size)} পার্ট)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Secondary Actions: Save .txt, Share, Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallActionPill(
                    label = if (uiState.isSavingFile) "সেভ হচ্ছে..." else ".txt সেভ",
                    icon = Icons.Rounded.SaveAlt,
                    onClick = onSaveTxt,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("script_save_txt_btn")
                )
                SmallActionPill(
                    label = "Share",
                    icon = Icons.Rounded.Share,
                    onClick = onShareAll,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("script_share_all_btn")
                )
                SmallActionPill(
                    label = if (showNotepadPreview) "প্রিভিউ বন্ধ" else "নোটপ্যাড প্রিভিউ",
                    icon = Icons.Rounded.Visibility,
                    active = showNotepadPreview,
                    onClick = onTogglePreview,
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("script_notepad_preview_toggle")
                )
            }

            AnimatedVisibility(visible = showNotepadPreview) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "নোটপ্যাডে যেমন দেখাবে (প্রথম ১৫০০ অক্ষর):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandAmber
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val previewSlice = remember(uiState.formattedNotepadOutput) {
                            val full = uiState.formattedNotepadOutput
                            if (full.length > 1500) full.take(1500) + "\n\n... (বাকি অংশ কপি করলে সম্পূর্ণ থাকবে)" else full
                        }
                        Text(
                            text = previewSlice,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    active: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) BrandCrimson.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (active) BrandCrimson.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) BrandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (active) BrandCrimson else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScriptPartCard(
    part: ScriptPartItem,
    isCopied: Boolean,
    canNudgeEarlier: Boolean,
    canNudgeLater: Boolean,
    onCopy: () -> Unit,
    onToggleDone: () -> Unit,
    onNudgeEarlier: () -> Unit,
    onNudgeLater: () -> Unit
) {
    var expanded by rememberSaveable(part.partNumber) { mutableStateOf(false) }

    val durationBadgeColor = when {
        part.estimatedSeconds <= 150 -> EmeraldSuccess
        part.estimatedSeconds <= 165 -> BrandAmber
        else -> ErrorRed
    }

    val cutAccent = when (part.cutQuality) {
        CutQuality.STRONG_TRANSITION -> EmeraldSuccess
        CutQuality.AI_SCENE_SHIFT -> BrandAmber
        CutQuality.SOFT_TRANSITION -> Color(0xFF38BDF8)
        CutQuality.PARAGRAPH_BREAK -> Color(0xFFA78BFA)
        CutQuality.SENTENCE_END -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            part.isDone -> EmeraldSuccess.copy(alpha = 0.55f)
            isCopied -> BrandCrimson.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        label = "part_border"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cardBorderColor),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("script_part_card_${part.partNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Header row: Part Number, Duration Pill, Word Count, Done Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (part.isDone) EmeraldSuccess.copy(alpha = 0.16f) else BrandCrimson.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "Part ${part.partNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (part.isDone) EmeraldSuccess else BrandCrimson,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = durationBadgeColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "~${ScriptSplitterEngine.formatDurationMmSs(part.estimatedSeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = durationBadgeColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "${part.wordCount} শব্দ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                // Voice Done Checkmark Toggle
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (part.isDone) EmeraldSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .clickable(onClick = onToggleDone)
                        .testTag("script_part_done_${part.partNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (part.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Mark part done",
                            tint = if (part.isDone) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (part.isDone) "ভয়েস ডান" else "মার্ক",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (part.isDone) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Smooth Transition Reason Pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cutAccent.copy(alpha = 0.11f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "✓ ${part.cutReasonBn}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cutAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            // Script body with highlighted opening transition phrase
            val highlightedBody = remember(part.text, part.openingTransitionPhrase, cutAccent) {
                val phrase = part.openingTransitionPhrase
                if (!phrase.isNullOrBlank() && part.text.startsWith(phrase, ignoreCase = true)) {
                    buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = cutAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append(part.text.substring(0, phrase.length))
                        }
                        append(part.text.substring(phrase.length))
                    }
                } else {
                    buildAnnotatedString { append(part.text) }
                }
            }

            Text(
                text = highlightedBody,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (part.isDone) 0.65f else 0.92f),
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
            )

            // Bottom Action Bar: Expand, Boundary Nudge (Part 2+), and 1-Tap Copy Part
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Expand/Collapse text
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { expanded = !expanded }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Expand part text",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = if (expanded) "ছোট" else "পুরোটা",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1-Sentence Boundary Fine-Tune for Part 2+
                if (part.partNumber >= 2) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = canNudgeEarlier, onClick = onNudgeEarlier)
                            .testTag("script_nudge_earlier_${part.partNumber}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Start 1 sentence earlier",
                                tint = if (canNudgeEarlier) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "আগে",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canNudgeEarlier) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = canNudgeLater, onClick = onNudgeLater)
                            .testTag("script_nudge_later_${part.partNumber}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Start 1 sentence later",
                                tint = if (canNudgeLater) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "পরে",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canNudgeLater) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // 1-Tap Copy Part
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCopied) EmeraldSuccess else BrandCrimson,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCopy)
                        .testTag("script_copy_part_${part.partNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Part ${part.partNumber}",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isCopied) "কপি হয়েছে" else "Copy Part ${part.partNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScriptSplitterSettingsCard(
    uiState: ScriptSplitterUiState,
    onSelectPace: (VoicePacePreset) -> Unit,
    onSelectTargetWords: (Int) -> Unit,
    onSelectMaxWords: (Int) -> Unit,
    onSelectSpacingStyle: (NotepadSpacingStyle) -> Unit,
    onSelectHeaderStyle: (PartHeaderStyle) -> Unit,
    onToggleIncludeDuration: (Boolean) -> Unit,
    onCustomCueWordsChange: (String) -> Unit
) {
    SaasCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ওয়ার্ড কাউন্ট ও নোটপ্যাড সেটিংস",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Direct Target Word Count per Part (Calibrated to user's 411 words = 2:10!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "প্রতি পার্টে টার্গেট ওয়ার্ড (আপনার ৪১১ শব্দ ≈ ২:১০ মি.)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val wordTargets = listOf(
                        360 to "~১:৫৫ মি.",
                        400 to "~২:০৬ • সেরা",
                        440 to "~২:২০ মি."
                    )
                    wordTargets.forEach { (w, hint) ->
                        SelectChip(
                            title = "${ScriptSplitterEngine.toBengaliDigits(w)} শব্দ",
                            subtitle = hint,
                            selected = uiState.targetWordsPerPart == w,
                            onClick = { onSelectTargetWords(w) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Max Word Ceiling (Strictly under 3:00!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "সর্বোচ্চ ওয়ার্ড লিমিট (ট্রানজিশন খুঁজতে সর্বোচ্চ যতদূর যাবে)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectChip(
                        title = "সর্বোচ্চ ৪৭৫ শব্দ",
                        subtitle = "~২:৩০ মি. সীমা",
                        selected = uiState.maxAllowedWords == 475,
                        onClick = { onSelectMaxWords(475) },
                        modifier = Modifier.weight(1f)
                    )
                    SelectChip(
                        title = "সর্বোচ্চ ৫০৫ শব্দ",
                        subtitle = "~২:৪০ মি. (সেরা)",
                        selected = uiState.maxAllowedWords == 505,
                        onClick = { onSelectMaxWords(505) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Voice Pace Calibration
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "AI ভয়েস বলার গতি (ক্যালিব্রেটেড WPM)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoicePacePreset.entries.forEach { preset ->
                        val selected = uiState.voicePace == preset
                        SelectChip(
                            title = preset.labelBn,
                            subtitle = preset.subtitleBn,
                            selected = selected,
                            onClick = { onSelectPace(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Notepad Blank Lines Spacing
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "নোটপ্যাডে পার্টগুলোর মাঝে ফাঁকা লাইন (Enter স্পেস)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotepadSpacingStyle.entries.forEach { style ->
                        SelectChip(
                            title = style.labelBn,
                            subtitle = null,
                            selected = uiState.spacingStyle == style,
                            onClick = { onSelectSpacingStyle(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Part Header Style
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "নোটপ্যাডে পার্ট হেডার স্টাইল",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PartHeaderStyle.entries.forEach { style ->
                        SelectChip(
                            title = style.sample,
                            subtitle = null,
                            selected = uiState.headerStyle == style,
                            onClick = { onSelectHeaderStyle(style) }
                        )
                    }
                }
            }

            // Toggle duration tag in header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "হেডারে সময় দেখাও (যেমন: Part 2 (~02:10))",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "বন্ধ থাকলে শুধু Part 2 লেখা থাকবে",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.includeDurationInHeader,
                    onCheckedChange = onToggleIncludeDuration,
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandCrimson)
                )
            }

            // Custom Bengali transition cue words
            OutlinedTextField(
                value = uiState.customCueWordsText,
                onValueChange = onCustomCueWordsChange,
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        text = "নিজস্ব ট্রানজিশন শব্দ (ঐচ্ছিক, কমা দিয়ে)",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                placeholder = {
                    Text(
                        text = "যেমন: মুভির এই পর্যায়ে, এবার দেখা যায়, পরের সিন",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SelectChip(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BrandCrimson.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (selected) BrandCrimson else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) BrandCrimson else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyScriptGuideCard() {
    SaasCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BrandCrimson.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = BrandCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "অডিও জোড়া লাগালে কেউ ধরতেই পারবে না!",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Google AI Studio ভয়েসওভারের জন্য বিশেষভাবে তৈরি",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GuideBullet(
                number = "১",
                text = "আপনার ভয়েস স্পিড (৪১১ শব্দ ≈ ২:১০ মি.) অনুযায়ী প্রতিটি পার্ট ~৪০০ শব্দ (সর্বোচ্চ ৪৭৫–৫০৫ শব্দ / ২:৩০–২:৪০ মি.) হিসেবে ভাগ হবে, কখনোই ৩:০০ মিনিটে যাবে না।"
            )
            GuideBullet(
                number = "২",
                text = "নতুন পার্ট সবসময় 'এরপর', 'কিছুক্ষণ পর', 'অন্যদিকে', 'পরের দিন', 'হঠাৎ' বা প্যারাগ্রাফ বিরতি থেকে শুরু করে, যাতে ভয়েসের সামান্য টোন পরিবর্তনও একদম স্বাভাবিক লাগে।"
            )
            GuideBullet(
                number = "৩",
                text = "১ ক্লিকে সম্পূর্ণ আউটপুট (Part 1, Part 2... পর্যাপ্ত ফাঁকা লাইনসহ) কপি করে সরাসরি আপনার Notepad-এ পেস্ট করতে পারবেন।"
            )
        }
    }
}

@Composable
private fun GuideBullet(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = EmeraldSuccess.copy(alpha = 0.16f),
            modifier = Modifier.size(22.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldSuccess
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
