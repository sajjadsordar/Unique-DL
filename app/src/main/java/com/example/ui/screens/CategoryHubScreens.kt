package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.RecentRunItem
import com.example.data.model.ToolCategory
import com.example.data.model.ToolExecutionState
import com.example.ui.components.GroupedToolSection
import com.example.ui.components.SaasCard
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bounceClick
import com.example.ui.theme.AccentNumberInfo
import com.example.util.MediaSaver

@Composable
fun YouTubeHubScreen(
    onToolClick: (ApiToolId) -> Unit,
    modifier: Modifier = Modifier
) {
    val youtubeTools = remember { ApiToolCatalog.byCategory(ToolCategory.YOUTUBE) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("youtube_hub_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "yt_header") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = "YouTube Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Videos, thumbnails, banners, live subscribers & monetization tools.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "yt_group") {
                StaggeredEntrance(index = 1) {
                    GroupedToolSection(
                        tools = youtubeTools,
                        onToolClick = { spec -> onToolClick(spec.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun NumberLookupHubScreen(
    inputText: String,
    executionState: ToolExecutionState,
    recentRuns: List<RecentRunItem>,
    onInputChange: (String) -> Unit,
    onExecute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isLoading = executionState is ToolExecutionState.Loading
    val numberHistory = remember(recentRuns) {
        recentRuns.filter { it.toolId == ApiToolId.NUMBER_INFO }.take(5)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("number_lookup_hub"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "num_header") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = "Number Info",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Check caller name, SIM company, WhatsApp & Telegram directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "num_input_card") {
                StaggeredEntrance(index = 1) {
                    SaasCard(animateSize = true) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = onInputChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("number_lookup_input"),
                                placeholder = {
                                    Text(
                                        text = "Enter phone number (e.g. 017XXXXXXXX)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Phone,
                                        contentDescription = null,
                                        tint = AccentNumberInfo
                                    )
                                },
                                trailingIcon = {
                                    if (inputText.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onInputChange("") },
                                            modifier = Modifier.testTag("number_clear_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = "Clear number",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                MediaSaver.readClipboard(context)?.let { onInputChange(it) }
                                            },
                                            modifier = Modifier.testTag("number_paste_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = "Paste number",
                                                tint = AccentNumberInfo
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(13.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        onExecute()
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentNumberInfo,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .bounceClick(enabled = !isLoading, scaleDown = 0.97f) {
                                        keyboard?.hide()
                                        onExecute()
                                    }
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(AccentNumberInfo, Color(0xFF059669))
                                        )
                                    )
                                    .testTag("number_lookup_submit_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Checking...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Check Number",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (executionState !is ToolExecutionState.Idle) {
                item(key = "num_result") {
                    AnimatedContent(
                        targetState = executionState,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "number_result_transition"
                    ) { targetState ->
                        ToolResultView(
                            toolId = ApiToolId.NUMBER_INFO,
                            state = targetState,
                            accentColor = AccentNumberInfo,
                            onRetry = onExecute
                        )
                    }
                }
            }

            if (numberHistory.isNotEmpty()) {
                item(key = "num_history") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel(text = "Recent Lookups")
                        RecentActivityList(
                            items = numberHistory,
                            onItemClick = { item ->
                                onInputChange(item.inputPreview)
                            }
                        )
                    }
                }
            }
        }
    }
}
