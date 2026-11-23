package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ToolCategory
import com.example.data.network.ResponseParser
import com.example.data.prefs.AppPreferences
import com.example.ui.components.BentoToolCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVip
import com.example.ui.theme.StudioIndigo
import com.example.ui.viewmodel.MasterUiState
import com.example.util.MediaSaver

@Composable
fun MasterDashboardScreen(
    uiState: MasterUiState,
    isAdFreeUnlocked: Boolean,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (ToolCategory?) -> Unit,
    onToolClick: (ApiToolId) -> Unit,
    onSmartPasteDetected: (ApiToolId, String) -> Unit,
    onOpenDeveloperDialog: () -> Unit,
    onOpenSecretDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val filteredTools = remember(uiState.searchQuery, uiState.selectedCategory) {
        ApiToolCatalog.allTools.filter { spec ->
            val matchesCategory = uiState.selectedCategory == null || spec.category == uiState.selectedCategory
            val q = uiState.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                spec.title.contains(q, ignoreCase = true) ||
                spec.shortTitle.contains(q, ignoreCase = true) ||
                spec.subtitle.contains(q, ignoreCase = true) ||
                spec.endpointLabel.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header Banner
            item(span = { GridItemSpan(columns) }) {
                MasterHeroHeader(
                    isAdFreeUnlocked = isAdFreeUnlocked,
                    onOpenDeveloperDialog = onOpenDeveloperDialog,
                    onOpenSecretDialog = onOpenSecretDialog
                )
            }

            // Smart Link Auto-Detect Strip
            item(span = { GridItemSpan(columns) }) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            val clip = MediaSaver.readClipboard(context)
                            if (clip.isNullOrBlank()) {
                                Toast.makeText(context, "Clipboard is empty — copy a link or number first", Toast.LENGTH_SHORT).show()
                            } else {
                                val detected = ResponseParser.detectToolFromUrl(clip)
                                if (detected != null) {
                                    onSmartPasteDetected(detected, clip)
                                } else {
                                    Toast.makeText(context, "Link not recognized — select a tool below", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .testTag("smart_paste_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = "Smart paste detect",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Paste & Auto-Detect",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to detect YouTube, TikTok, IG, FB, X, Pin or Number",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Search Field
            item(span = { GridItemSpan(columns) }) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input"),
                    placeholder = { Text("Search 12 APIs (YouTube, TikTok, FB, Number...)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search APIs",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )
                )
            }

            // Category Filter Chips
            item(span = { GridItemSpan(columns) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("All (${ApiToolCatalog.allTools.size})") },
                            modifier = Modifier.testTag("filter_chip_all"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    items(ToolCategory.entries.size) { index ->
                        val cat = ToolCategory.entries[index]
                        val count = ApiToolCatalog.byCategory(cat).size
                        FilterChip(
                            selected = uiState.selectedCategory == cat,
                            onClick = {
                                onCategorySelect(if (uiState.selectedCategory == cat) null else cat)
                            },
                            label = { Text("${cat.displayName} ($count)") },
                            modifier = Modifier.testTag("filter_chip_${cat.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Section Title
            item(span = { GridItemSpan(columns) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.selectedCategory?.displayName?.plus(" Suite") ?: "All Master APIs",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${filteredTools.size} ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Bento Grid of Tools
            items(filteredTools, key = { it.id.routeKey }) { spec ->
                BentoToolCard(
                    spec = spec,
                    onClick = { onToolClick(spec.id) }
                )
            }

            // Developer Credit & Discreet Secret Option Footer Card
            item(span = { GridItemSpan(columns) }) {
                DeveloperSignatureCard(
                    isAdFreeUnlocked = isAdFreeUnlocked,
                    onOpenSecretDialog = onOpenSecretDialog,
                    onOpenDeveloperDialog = onOpenDeveloperDialog
                )
            }

            item(span = { GridItemSpan(columns) }) {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun MasterHeroHeader(
    isAdFreeUnlocked: Boolean,
    onOpenDeveloperDialog: () -> Unit,
    onOpenSecretDialog: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.14f),
                            StudioIndigo.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.unique_dl_logo),
                    contentDescription = "Unique DL Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSecretDialog)
                        .testTag("hero_logo_secret_trigger")
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Unique DL",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAdFreeUnlocked) EmeraldVip.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isAdFreeUnlocked) "VIP" else "PRO",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAdFreeUnlocked) EmeraldVip else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "12 Downloader & Lookup APIs • By ${AppPreferences.DEVELOPER_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenDeveloperDialog,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .testTag("developer_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Developer and settings",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun DeveloperSignatureCard(
    isAdFreeUnlocked: Boolean,
    onOpenSecretDialog: () -> Unit,
    onOpenDeveloperDialog: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isAdFreeUnlocked) EmeraldVip.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDeveloperDialog)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Developer: ${AppPreferences.DEVELOPER_NAME}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isAdFreeUnlocked) "VIP Ad-Free Mode Unlocked" else "Unique DL • All 12 APIs Integrated",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isAdFreeUnlocked) EmeraldVip else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(10.dp))

            // Dedicated Secret Option trigger pill
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSecretDialog)
                    .testTag("footer_secret_option_btn"),
                shape = RoundedCornerShape(12.dp),
                color = if (isAdFreeUnlocked) EmeraldVip.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (isAdFreeUnlocked) EmeraldVip.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isAdFreeUnlocked) Icons.Rounded.VerifiedUser else Icons.Rounded.Key,
                        contentDescription = "Secret VIP Option",
                        tint = if (isAdFreeUnlocked) EmeraldVip else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isAdFreeUnlocked) "VIP" else "Secret",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAdFreeUnlocked) EmeraldVip else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
