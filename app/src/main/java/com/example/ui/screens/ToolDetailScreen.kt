package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiServerCatalog
import com.example.data.model.ApiServerOption
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ToolExecutionState
import com.example.data.network.ResponseParser
import com.example.ui.components.BrandIconBadge
import com.example.ui.components.SaasCard
import com.example.ui.theme.UdlRed
import com.example.util.MediaSaver
import kotlinx.coroutines.delay

@Composable
fun ToolDetailScreen(
    toolId: ApiToolId,
    inputText: String,
    extraParamText: String,
    executionState: ToolExecutionState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onExtraParamChange: (String) -> Unit,
    onExecute: () -> Unit,
    onClearResult: () -> Unit,
    selectedServerId: String = ApiServerCatalog.AUTO_SERVER_ID,
    onSelectServer: (String) -> Unit = {},
    onSwitchTool: (ApiToolId, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val spec = remember(toolId) { ApiToolCatalog.getSpec(toolId) }
    val serverOptions = remember(toolId) { ApiServerCatalog.optionsFor(toolId) }

    var liveAutoRefresh by rememberSaveable(toolId) { mutableStateOf(false) }

    LaunchedEffect(liveAutoRefresh, inputText) {
        if (liveAutoRefresh && spec.supportsLiveRefresh && inputText.isNotBlank()) {
            while (liveAutoRefresh) {
                delay(15_000L)
                onExecute()
            }
        }
    }

    val isLoading = executionState is ToolExecutionState.Loading
    val isPhoneTool = toolId == ApiToolId.NUMBER_INFO
    val isDownloadTool = toolId in setOf(
        ApiToolId.YT_VIDEO_DL, ApiToolId.TIKTOK_DL, ApiToolId.FACEBOOK_DL,
        ApiToolId.INSTAGRAM_DL, ApiToolId.PINTEREST_DL, ApiToolId.X_TWITTER_DL,
        ApiToolId.YT_THUMBNAIL, ApiToolId.YT_BANNER
    )

    val videoDownloadTools = remember {
        setOf(
            ApiToolId.YT_VIDEO_DL, ApiToolId.TIKTOK_DL, ApiToolId.FACEBOOK_DL,
            ApiToolId.INSTAGRAM_DL, ApiToolId.PINTEREST_DL, ApiToolId.X_TWITTER_DL
        )
    }
    val mismatchedTool = remember(toolId, inputText) {
        if (toolId !in videoDownloadTools || inputText.isBlank()) {
            null
        } else {
            val detected = ResponseParser.detectToolFromUrl(inputText)
            if (detected != null && detected != toolId && detected in videoDownloadTools) {
                detected
            } else {
                null
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Clean Tool Header Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tool_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    BrandIconBadge(
                        toolId = toolId,
                        accentColor = spec.accentColor,
                        sizeDp = 34,
                        iconSizeDp = 18,
                        cornerDp = 10
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    if (executionState !is ToolExecutionState.Idle) {
                        IconButton(
                            onClick = onClearResult,
                            modifier = Modifier.testTag("tool_clear_result_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear results",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("tool_detail_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "input_deck") {
                    SaasCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = spec.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = inputText,
                                onValueChange = onInputChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tool_input_field"),
                                placeholder = {
                                    Text(
                                        text = spec.inputPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isPhoneTool) Icons.Rounded.Phone else Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (inputText.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onInputChange("") },
                                            modifier = Modifier.testTag("tool_input_clear_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = "Clear",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                MediaSaver.readClipboard(context)?.let { onInputChange(it) }
                                            },
                                            modifier = Modifier.testTag("tool_input_paste_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = "Paste",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (isPhoneTool) KeyboardType.Phone else KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        keyboard?.hide()
                                        onExecute()
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )

                            if (toolId == ApiToolId.YT_VIDEO_DL) {
                                val currentMode = if (extraParamText.equals("audio", ignoreCase = true)) "audio" else "video"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ModeSegmentPill(
                                        label = "Video (MP4)",
                                        icon = Icons.Rounded.Movie,
                                        selected = currentMode == "video",
                                        testTag = "yt_mode_video_pill",
                                        onClick = { onExtraParamChange("video") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ModeSegmentPill(
                                        label = "Audio (MP3)",
                                        icon = Icons.Rounded.MusicNote,
                                        selected = currentMode == "audio",
                                        testTag = "yt_mode_audio_pill",
                                        onClick = { onExtraParamChange("audio") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (serverOptions.isNotEmpty()) {
                                ServerSelectorStrip(
                                    options = serverOptions,
                                    selectedServerId = selectedServerId,
                                    onSelect = onSelectServer
                                )
                            }

                            if (mismatchedTool != null) {
                                val targetSpec = ApiToolCatalog.getSpec(mismatchedTool)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Detected ${targetSpec.shortTitle} link",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                keyboard?.hide()
                                                onSwitchTool(mismatchedTool, inputText.trim())
                                            },
                                            modifier = Modifier.testTag("switch_detected_tool_button")
                                        ) {
                                            Text("Switch & Fetch")
                                        }
                                    }
                                }
                            }

                            if (spec.extraParamLabel != null) {
                                OutlinedTextField(
                                    value = extraParamText,
                                    onValueChange = onExtraParamChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tool_extra_param_field"),
                                    label = { Text(spec.extraParamLabel) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            }

                            if (spec.supportsLiveRefresh) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Auto-refresh every 15s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = liveAutoRefresh,
                                        onCheckedChange = { liveAutoRefresh = it },
                                        modifier = Modifier.testTag("live_refresh_switch")
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    keyboard?.hide()
                                    onExecute()
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("tool_execute_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = UdlRed,
                                    contentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Fetching...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isDownloadTool) Icons.Rounded.Download else Icons.Rounded.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = spec.actionLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                if (executionState !is ToolExecutionState.Idle) {
                    item(key = "result_section") {
                        ToolResultView(
                            toolId = toolId,
                            state = executionState,
                            accentColor = spec.accentColor,
                            onRetry = onExecute
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val bgColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "mode_pill_bg"
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "mode_pill_border"
    )
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "mode_pill_content"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier
            .height(44.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun ServerSelectorStrip(
    options: List<ApiServerOption>,
    selectedServerId: String,
    onSelect: (String) -> Unit
) {
    val uniqueOptions = remember(options) {
        val distinct = options.distinctBy { it.id }
        if (distinct.any { it.id == ApiServerCatalog.AUTO_SERVER_ID }) {
            distinct
        } else {
            listOf(
                ApiServerOption(
                    id = ApiServerCatalog.AUTO_SERVER_ID,
                    label = "Auto (Fastest)",
                    shortName = "Auto"
                )
            ) + distinct
        }
    }
    val isAuto = selectedServerId == ApiServerCatalog.AUTO_SERVER_ID
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_selector_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Server Engine",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (isAuto) "Fastest auto-race" else "Manual override",
                style = MaterialTheme.typography.labelSmall,
                color = if (isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(uniqueOptions, key = { it.id }) { option ->
                val isAutoOption = option.id == ApiServerCatalog.AUTO_SERVER_ID
                ServerChoiceChip(
                    label = option.label,
                    icon = if (isAutoOption) Icons.Rounded.Bolt else null,
                    selected = selectedServerId == option.id,
                    testTag = "server_chip_${option.id}",
                    onClick = { onSelect(option.id) }
                )
            }
        }
    }
}

@Composable
private fun ServerChoiceChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val bgColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            UdlRed.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "server_chip_bg"
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            UdlRed.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "server_chip_border"
    )
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "server_chip_content"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(11.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .height(36.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
