package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import com.example.util.MediaSaver
import com.example.util.applyCustomAppCheckDebugToken
import com.example.util.getOrCreateDeviceDebugToken
import com.example.util.isCustomAppCheckDebugMode
import com.example.util.resetAppCheckToAutoRecaptcha
import com.example.util.verifyAppCheckTokenAsync

@Composable
fun DeveloperProfileDialog(
    visible: Boolean,
    isDarkMode: Boolean,
    totalExecutions: Int,
    expandAiSetupInitially: Boolean = false,
    onDismiss: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onOpenHistoryReport: () -> Unit = {}
) {
    if (!visible) return

    val context = LocalContext.current
    var showAiSetup by remember(visible, expandAiSetupInitially) {
        mutableStateOf(expandAiSetupInitially)
    }
    var isDebugTokenMode by remember(visible) {
        mutableStateOf(isCustomAppCheckDebugMode(context))
    }
    var tokenInput by remember(visible) {
        mutableStateOf(getOrCreateDeviceDebugToken(context))
    }
    var isTestingToken by remember(visible) { mutableStateOf(false) }
    var testPassed by remember(visible) { mutableStateOf<Boolean?>(null) }
    var testStatusMessage by remember(visible) { mutableStateOf<String?>(null) }

    fun runTokenVerification() {
        isTestingToken = true
        testStatusMessage = null
        verifyAppCheckTokenAsync { ok, message ->
            isTestingToken = false
            testPassed = ok
            testStatusMessage = message
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_udl_brand),
                    contentDescription = "Unique DL Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Unique DL",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Developed by Sajjad Sordar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "All-in-one video downloader, YouTube studio toolkit, AI assistant, and phone number lookup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dark Theme",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { onToggleDarkMode() },
                        modifier = Modifier.testTag("dialog_dark_mode_switch")
                    )
                }

                if (totalExecutions > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Session requests",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$totalExecutions",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // AI Chat App Check Setup & Diagnostics (for physical Debug APKs)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        0.8.dp,
                        if (showAiSetup) BrandEmerald.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { showAiSetup = !showAiSetup },
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toggle_ai_appcheck_setup")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDebugTokenMode) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = BrandEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "AI Chat App Check Setup",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isDebugTokenMode) "Mode: Debug Token" else "Mode: Auto (reCAPTCHA)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (showAiSetup) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = showAiSetup) {
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text(
                                    text = "If AI Chat shows an App Check error on a sideloaded Debug APK, copy this device token, add it in Firebase Console → App Check → Apps → Unique DL → Manage debug tokens, then tap Apply & Test.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = tokenInput,
                                    onValueChange = { tokenInput = it },
                                    singleLine = true,
                                    label = { Text("App Check Debug Token") },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                MediaSaver.copyToClipboard(context, "App Check Debug Token", tokenInput.trim())
                                            },
                                            modifier = Modifier.testTag("copy_appcheck_token_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy token",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("appcheck_token_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val applied = applyCustomAppCheckDebugToken(context, tokenInput)
                                            if (applied) {
                                                isDebugTokenMode = true
                                                runTokenVerification()
                                            } else {
                                                testPassed = false
                                                testStatusMessage = "Enter a valid debug token (at least 8 characters)."
                                            }
                                        },
                                        enabled = !isTestingToken,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BrandEmerald,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("apply_appcheck_token_button")
                                    ) {
                                        if (isTestingToken) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Text(
                                                text = "Apply & Test",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            resetAppCheckToAutoRecaptcha(context)
                                            isDebugTokenMode = false
                                            runTokenVerification()
                                        },
                                        enabled = !isTestingToken,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("reset_appcheck_auto_button")
                                    ) {
                                        Text(
                                            text = "Auto",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }

                                if (!testStatusMessage.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (testPassed == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (testPassed == true) EmeraldSuccess else ErrorRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = testStatusMessage.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (testPassed == true) EmeraldSuccess else ErrorRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenHistoryReport,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_history_report_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = BrandEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Admin Review",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandEmerald
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_developer_dialog_button")
            ) {
                Text("Close")
            }
        }
    )
}

/**
 * Transparent opt-in dialog showing the exact Activity History summary before sending to Telegram.
 * Nothing is ever sent unless the user reviews the preview and explicitly taps Send.
 */
@Composable
fun HistoryReportDialog(
    visible: Boolean,
    isSending: Boolean,
    statusMessage: String?,
    succeeded: Boolean,
    buildPreview: (String) -> String,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    var note by remember(visible) { mutableStateOf("") }
    val preview = remember(note, visible) { buildPreview(note) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Share History Report",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Only the preview shown below will be sent to the developer's Telegram when you tap Send.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 160) note = it },
                    singleLine = true,
                    label = { Text("Optional feedback note") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_report_note_input")
                )

                if (!statusMessage.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (succeeded) EmeraldSuccess else ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (succeeded) EmeraldSuccess else ErrorRed
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(note) },
                enabled = !isSending,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_send_history_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sending…")
                } else {
                    Text("Send Report", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSending
            ) {
                Text(if (succeeded) "Done" else "Cancel")
            }
        }
    )
}
