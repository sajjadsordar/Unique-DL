package com.example.ui.screens

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomFontItem
import com.example.data.model.OnlineBanglaFontCatalog
import com.example.data.model.OnlineBanglaFontItem
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailColorPalettes
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.data.model.ThumbnailFontCategory
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailPreset
import com.example.data.model.ThumbnailStudioConfig
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import java.io.File
import kotlin.math.roundToInt

/**
 * TAB 1: Viral Preset Templates, Layout Switcher, Manual Bengali Text Inputs, Corner Stamp, and 16+ Bengali Fonts.
 */
@Composable
fun ThumbnailTextStyleTab(
    config: ThumbnailStudioConfig,
    customFonts: List<CustomFontItem>,
    downloadingFontId: String?,
    selectedExtraLayerId: String?,
    onApplyPreset: (ThumbnailPreset) -> Unit,
    onSelectLayout: (ThumbnailLayoutStyle) -> Unit,
    onPrimaryTextChange: (String) -> Unit,
    onSecondaryTextChange: (String) -> Unit,
    onApplySampleTexts: (String, String) -> Unit,
    onAddExtraLayer: (String) -> Unit,
    onSelectExtraLayer: (String?) -> Unit,
    onUpdateExtraLayer: (String, (ThumbnailExtraTextLayer) -> ThumbnailExtraTextLayer) -> Unit,
    onDuplicateExtraLayer: (String) -> Unit,
    onDeleteExtraLayer: (String) -> Unit,
    onActivateDragForLayer: (String) -> Unit,
    onSelectFont: (ThumbnailBanglaFont) -> Unit,
    onSelectKickerFont: (ThumbnailBanglaFont) -> Unit,
    onPickCustomFont: () -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onDownloadOnlineFont: (OnlineBanglaFontItem) -> Unit,
    onToggleCornerBadge: (Boolean) -> Unit,
    onCornerBadgeTopChange: (String) -> Unit,
    onCornerBadgeBottomChange: (String) -> Unit,
    onCornerBadgeTopColorChange: (Int) -> Unit
) {
    var selectedFontCategory by rememberSaveable { mutableStateOf(ThumbnailFontCategory.ALL) }
    var showOnlineStore by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Visual Preset Gallery (Replicating all viral Bangladeshi YouTube movie-recap styles)
        SaasCard(cornerRadius = 20.dp) {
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
                    Text(
                        text = "১-ট্যাপ থাম্বনেইল ডিজাইন (১০টি রেডি স্টাইল)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = config.preset.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BrandEmerald
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(ThumbnailPreset.entries, key = { it.name }) { preset ->
                        val selected = config.preset == preset
                        PresetMiniThumbCard(
                            preset = preset,
                            selected = selected,
                            onClick = { onApplyPreset(preset) }
                        )
                    }
                }

                // Layout quick-switcher row
                Text(
                    text = "ফ্রেম লেআউট পরিবর্তন করুন",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(ThumbnailLayoutStyle.entries, key = { it.name }) { layout ->
                        val selected = config.layout == layout
                        Surface(
                            onClick = { onSelectLayout(layout) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("thumb_layout_${layout.name.lowercase()}")
                        ) {
                            Text(
                                text = layout.bengaliName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Manual Bengali Text Editor
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "নিজের বাংলা লেখা লিখুন",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val label1 = when (config.layout) {
                    ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM -> "বাম অংশের লেখা (হলুদ বার)"
                    ThumbnailLayoutStyle.HORROR_HERO_LEFT,
                    ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> "উপরের ছোট লেখা (কিকার — যেমন: অভিশপ্ত)"
                    else -> "১ম লাইনের লেখা (উপরের বার)"
                }
                val label2 = when (config.layout) {
                    ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM -> "ডান অংশের লেখা (কালো/নীল বার)"
                    ThumbnailLayoutStyle.HORROR_HERO_LEFT,
                    ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> "নিচের বড় হিরো শব্দ (যেমন: কবর / গ্রাম / বলি)"
                    else -> "২য় লাইনের লেখা (নিচের বার)"
                }

                OutlinedTextField(
                    value = config.primaryText,
                    onValueChange = onPrimaryTextChange,
                    label = { Text(label1) },
                    placeholder = { Text("যেমন: শহরে চলে এল") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumb_line1_input")
                )

                OutlinedTextField(
                    value = config.secondaryText,
                    onValueChange = onSecondaryTextChange,
                    label = { Text(label2) },
                    placeholder = { Text("যেমন: ভয়ানক দানবেরা") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumb_line2_input")
                )

                // Quick viral sample chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ThumbnailColorPalettes.quickBanglaSamples) { (l1, l2) ->
                        Surface(
                            onClick = { onApplySampleTexts(l1, l2) },
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "$l1 • $l2",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2B. Extra Custom Text Layers (Horror & Any Template!)
        ExtraTextLayersCard(
            layers = config.extraTextLayers,
            selectedLayerId = selectedExtraLayerId,
            customFonts = customFonts,
            onAddLayer = onAddExtraLayer,
            onSelectLayer = onSelectExtraLayer,
            onUpdateLayer = onUpdateExtraLayer,
            onDuplicateLayer = onDuplicateExtraLayer,
            onDeleteLayer = onDeleteExtraLayer,
            onActivateDragForLayer = onActivateDragForLayer
        )

        // 3. 26 Authentic Bengali Display Fonts + 1-Tap Online Free Font Store + Custom TTF Importer
        SaasCard(cornerRadius = 20.dp) {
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
                            text = "বাংলা প্রো ফন্ট (২৬টি অফলাইন + অনলাইন স্টোর)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "হিন্দ বোল্ড, কোহিনূর, শরীফ, লিপিঘর, হরর ও ক্যালিগ্রাফি ফন্ট",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = onPickCustomFont,
                        shape = RoundedCornerShape(10.dp),
                        color = BrandEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, BrandEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("thumb_import_custom_font")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = BrandEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = ".TTF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BrandEmerald
                            )
                        }
                    }
                }

                // Category filter chips + Online Font Store toggle
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ThumbnailFontCategory.entries, key = { it.name }) { cat ->
                        val active = !showOnlineStore && selectedFontCategory == cat
                        Surface(
                            onClick = {
                                showOnlineStore = false
                                selectedFontCategory = cat
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (active) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = cat.bengaliLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    item(key = "online_font_store_tab") {
                        Surface(
                            onClick = { showOnlineStore = !showOnlineStore },
                            shape = RoundedCornerShape(9.dp),
                            color = if (showOnlineStore) EmeraldSuccess else EmeraldSuccess.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("thumb_online_font_store_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    tint = if (showOnlineStore) Color.White else EmeraldSuccess,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "আরো ১৬+ ফ্রি ডাউনলোড",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showOnlineStore) Color.White else EmeraldSuccess
                                )
                            }
                        }
                    }
                }

                // Online 1-Tap Free Bangladeshi Unicode Font Downloader
                if (showOnlineStore) {
                    val installedFileNames = remember(customFonts) {
                        customFonts.map { File(it.filePath).name }.toSet()
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OnlineBanglaFontCatalog.fonts, key = { it.id }) { item ->
                            val isInstalled = installedFileNames.contains(item.fileName)
                            val isDownloading = downloadingFontId == item.id
                            val isSelected = config.customFontPath?.endsWith(item.fileName) == true
                            Surface(
                                onClick = { onDownloadOnlineFont(item) },
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isSelected -> BrandEmerald
                                    isInstalled -> EmeraldSuccess.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isSelected -> BrandEmerald
                                        isInstalled -> EmeraldSuccess
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.testTag("thumb_online_font_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = item.bengaliName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isInstalled) "${item.styleHint} • ডাউনলোডেড ✓" else "${item.styleHint} • ফ্রি ডাউনলোড",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (isSelected) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isDownloading) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = BrandEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isInstalled) Icons.Rounded.Check else Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            tint = when {
                                                isSelected -> Color.White
                                                isInstalled -> EmeraldSuccess
                                                else -> BrandEmerald
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // User's downloaded / imported custom .ttf/.otf fonts (shared with Video Studio!)
                if (customFonts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(customFonts, key = { it.filePath }) { item ->
                            val selected = config.customFontPath == item.filePath
                            val customFamily = remember(item.filePath) {
                                runCatching { FontFamily(Typeface.createFromFile(File(item.filePath))) }.getOrNull()
                            }
                            Surface(
                                onClick = { onSelectCustomFont(item.filePath) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "অআ বাংলা",
                                            fontFamily = customFamily,
                                            fontSize = 14.sp,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteCustomFont(item.filePath) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Delete font",
                                            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 26 Built-in Authentic Bengali Font Cards showing REAL glyph preview!
                val visibleFonts = remember(selectedFontCategory) {
                    if (selectedFontCategory == ThumbnailFontCategory.ALL) {
                        ThumbnailBanglaFont.entries
                    } else {
                        ThumbnailBanglaFont.entries.filter { it.category == selectedFontCategory }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visibleFonts, key = { it.name }) { font ->
                        val selected = config.customFontPath == null && config.font == font
                        val previewFamily = remember(font.fontRes) {
                            FontFamily(Font(font.fontRes))
                        }
                        Surface(
                            onClick = { onSelectFont(font) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("thumb_font_${font.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "ভয়ানক গল্প",
                                    fontFamily = previewFamily,
                                    fontSize = 15.sp,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = font.bengaliName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = if (selected) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Optional separate kicker font picker for Horror / Cinema layouts
                if (!config.layout.usesSolidBoxes && config.customFontPath == null) {
                    Text(
                        text = "উপরের ছোট লাইনের (কিকার) আলাদা ফন্ট",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(ThumbnailBanglaFont.entries, key = { "k_${it.name}" }) { font ->
                            val selected = config.kickerFont == font
                            Surface(
                                onClick = { onSelectKickerFont(font) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Text(
                                    text = font.bengaliName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Optional Corner Category Stamp (like "থাই / হরর" in Image 3)
        SaasCard(cornerRadius = 20.dp) {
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
                            text = "কর্নার ক্যাটাগরি ট্যাগ (যেমন: থাই হরর)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "উপরের ডান কোণায় স্টাইলিশ ট্যাগ বসান",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.showCornerBadge,
                        onCheckedChange = onToggleCornerBadge,
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald)
                    )
                }

                if (config.showCornerBadge) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = config.cornerBadgeTop,
                            onValueChange = onCornerBadgeTopChange,
                            label = { Text("বড় শব্দ") },
                            placeholder = { Text("থাই") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = config.cornerBadgeBottom,
                            onValueChange = onCornerBadgeBottomChange,
                            label = { Text("নিচের শব্দ") },
                            placeholder = { Text("হরর") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ThumbnailColorSwatchRow(
                        label = "ট্যাগের উপরের কালার",
                        colors = ThumbnailColorPalettes.textColors,
                        selectedColor = config.cornerBadgeTopColor,
                        onSelect = onCornerBadgeTopColorChange
                    )
                }
            }
        }
    }
}

/**
 * TAB 2: Bar/Box Backgrounds, Text Colors, Outer Frame Border, Outline, Shadow, 3D Gloss, and Sizes.
 */
@Composable
fun ThumbnailColorsBorderTab(
    config: ThumbnailStudioConfig,
    onSetBox1Bg: (Int) -> Unit,
    onSetBox1Text: (Int) -> Unit,
    onSetBox2Bg: (Int) -> Unit,
    onSetBox2Text: (Int) -> Unit,
    onSwapColors: () -> Unit,
    onToggleBorder: (Boolean) -> Unit,
    onSetBorderColor: (Int) -> Unit,
    onSetBorderThickness: (Float) -> Unit,
    onToggleOutline: (Boolean) -> Unit,
    onSetOutlineColor: (Int) -> Unit,
    onToggleGlossy3D: (Boolean) -> Unit,
    onSetShadowIntensity: (Float) -> Unit,
    onSetTextScale: (Float) -> Unit,
    onSetHeroWordScale: (Float) -> Unit,
    onToggleBoxAutoFit: (Boolean) -> Unit,
    onSetManualBoxWidth: (Float) -> Unit,
    onSetBoxHeightScale: (Float) -> Unit,
    onSetBoxPaddingScale: (Float) -> Unit,
    onSetBoxCornerRadius: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Box & Text Colors Card
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "বার ব্যাকগ্রাউন্ড ও লেখার কালার",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        onClick = onSwapColors,
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Swap colors",
                                tint = BrandEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "অদল-বদল",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                ThumbnailColorSwatchRow(
                    label = "১ম অংশ / লাইনের ব্যাকগ্রাউন্ড কালার",
                    colors = ThumbnailColorPalettes.boxColors,
                    selectedColor = config.box1BgColor,
                    onSelect = onSetBox1Bg
                )
                ThumbnailColorSwatchRow(
                    label = "১ম অংশ / লাইনের লেখার কালার",
                    colors = ThumbnailColorPalettes.textColors,
                    selectedColor = config.box1TextColor,
                    onSelect = onSetBox1Text
                )
                ThumbnailColorSwatchRow(
                    label = "২য় অংশ / লাইনের ব্যাকগ্রাউন্ড কালার",
                    colors = ThumbnailColorPalettes.boxColors,
                    selectedColor = config.box2BgColor,
                    onSelect = onSetBox2Bg
                )
                ThumbnailColorSwatchRow(
                    label = "২য় অংশ / লাইনের লেখার কালার",
                    colors = ThumbnailColorPalettes.textColors,
                    selectedColor = config.box2TextColor,
                    onSelect = onSetBox2Text
                )
            }
        }

        // 2. Outer Frame Border Card (Crisp Yellow / Red / Custom border around full 16:9 image)
        SaasCard(cornerRadius = 20.dp) {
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
                            text = "চারপাশের ফ্রেম বর্ডার",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "হলুদ, লাল বা পছন্দের রঙে ১৬:৯ বর্ডার দিন",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.borderEnabled,
                        onCheckedChange = onToggleBorder,
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald)
                    )
                }

                if (config.borderEnabled) {
                    ThumbnailColorSwatchRow(
                        label = "বর্ডার কালার",
                        colors = ThumbnailColorPalettes.borderColors,
                        selectedColor = config.borderColor,
                        onSelect = onSetBorderColor
                    )
                    ThumbnailLabeledSliderRow(
                        label = "বর্ডার পুরুত্ব",
                        valueText = "${(config.borderThickness * 100).roundToInt()}%",
                        value = config.borderThickness,
                        range = 0.08f..1.0f,
                        onValueChange = onSetBorderThickness
                    )
                }
            }
        }

        // 3. Text Effects, Size, 3D Gloss, Outline & Shadow
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "লেখার সাইজ ও প্রিমিয়াম ইফেক্ট",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                ThumbnailLabeledSliderRow(
                    label = "লেখার সাইজ",
                    valueText = "${(config.textScale * 100).roundToInt()}%",
                    value = config.textScale,
                    range = 0.65f..1.45f,
                    onValueChange = onSetTextScale
                )

                if (config.layout == ThumbnailLayoutStyle.HORROR_HERO_LEFT ||
                    config.layout == ThumbnailLayoutStyle.HORROR_HERO_RIGHT
                ) {
                    ThumbnailLabeledSliderRow(
                        label = "বড় হিরো শব্দের সাইজ",
                        valueText = "${"%.1f".format(config.heroWordScale)}x",
                        value = config.heroWordScale,
                        range = 1.5f..3.4f,
                        onValueChange = onSetHeroWordScale
                    )
                } else {
                    // Auto-Fit vs Manual Background Box Width & Height controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "অটো-ফিট ব্যাকগ্রাউন্ড বক্স",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (config.boxAutoFit) {
                                    "চালু: নতুন লেখা অনুযায়ী বক্স অটো ছোট-বড় হবে"
                                } else {
                                    "ম্যানুয়াল: নিচের স্লাইডার দিয়ে বক্সের প্রস্থ সেট করুন"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.boxAutoFit,
                            onCheckedChange = onToggleBoxAutoFit,
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald),
                            modifier = Modifier.testTag("thumb_box_autofit_switch")
                        )
                    }

                    if (!config.boxAutoFit) {
                        ThumbnailLabeledSliderRow(
                            label = "বক্সের প্রস্থ (ম্যানুয়াল Width)",
                            valueText = "${(config.manualBoxWidthRatio * 100).roundToInt()}%",
                            value = config.manualBoxWidthRatio,
                            range = 0.30f..0.98f,
                            onValueChange = onSetManualBoxWidth
                        )
                    } else {
                        ThumbnailLabeledSliderRow(
                            label = "বক্সের দুই পাশের ফাঁকা (Side Padding)",
                            valueText = "${(config.boxPaddingScale * 100).roundToInt()}%",
                            value = config.boxPaddingScale,
                            range = 0.55f..1.85f,
                            onValueChange = onSetBoxPaddingScale
                        )
                    }

                    ThumbnailLabeledSliderRow(
                        label = "ব্যাকগ্রাউন্ড বক্সের উচ্চতা (Height)",
                        valueText = "${(config.boxHeightScale * 100).roundToInt()}%",
                        value = config.boxHeightScale,
                        range = 0.72f..1.55f,
                        onValueChange = onSetBoxHeightScale
                    )

                    ThumbnailLabeledSliderRow(
                        label = "বক্স কর্নার রাউন্ড",
                        valueText = "${config.boxCornerRadius.roundToInt()}px",
                        value = config.boxCornerRadius,
                        range = 0f..22f,
                        onValueChange = onSetBoxCornerRadius
                    )
                }

                ThumbnailLabeledSliderRow(
                    label = "শ্যাডো গভীরতা",
                    valueText = "${(config.shadowIntensity * 100).roundToInt()}%",
                    value = config.shadowIntensity,
                    range = 0f..1f,
                    onValueChange = onSetShadowIntensity
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "৩ডি গ্লসি ইফেক্ট (ব্লাড/হরর টাইটেল)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = config.glossy3DEffect,
                        onCheckedChange = onToggleGlossy3D,
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "লেখার চারপাশে আউটলাইন স্ট্রোক",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = config.textOutlineEnabled,
                        onCheckedChange = onToggleOutline,
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald)
                    )
                }

                if (config.textOutlineEnabled) {
                    ThumbnailColorSwatchRow(
                        label = "আউটলাইন কালার",
                        colors = ThumbnailColorPalettes.textColors.take(8),
                        selectedColor = config.textOutlineColor,
                        onSelect = onSetOutlineColor
                    )
                }
            }
        }
    }
}

/**
 * TAB 3: Free Text Positioning, Photo Zoom/Contrast/Vignette, Watermark & HD 1280x720 Export.
 */
@Composable
fun ThumbnailPositionPhotoTab(
    config: ThumbnailStudioConfig,
    isSaving: Boolean,
    onSetTextPosition: (Float, Float) -> Unit,
    onSetPhotoZoom: (Float) -> Unit,
    onSetPhotoOffset: (Float, Float) -> Unit,
    onSetPhotoContrast: (Float) -> Unit,
    onSetPhotoSaturation: (Float) -> Unit,
    onSetVignette: (Float) -> Unit,
    onSetWatermarkText: (String) -> Unit,
    onSetWatermarkColor: (Int) -> Unit,
    onSetWatermarkAlpha: (Float) -> Unit,
    onSaveHd: () -> Unit,
    onShareHd: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Free Position Control
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "লেখার পজিশন (উপরের প্রিভিউতে আঙুল দিয়েও টেনে সরান)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val quickAnchors = remember {
                    listOf(
                        Triple("স্প্লিট রেফ", 0.50f, 0.81f),
                        Triple("নিচ-মাঝে", 0.50f, 0.895f),
                        Triple("নিচ-বামে", 0.036f, 0.822f),
                        Triple("উপর-বামে", 0.031f, 0.172f),
                        Triple("হরর বামে", 0.24f, 0.50f),
                        Triple("হরর ডানে", 0.76f, 0.50f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(quickAnchors) { (label, ax, ay) ->
                        Surface(
                            onClick = { onSetTextPosition(ax, ay) },
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                ThumbnailLabeledSliderRow(
                    label = "ডানে ↔ বামে (X)",
                    valueText = "${(config.textBlockX * 100).roundToInt()}%",
                    value = config.textBlockX,
                    range = 0.02f..0.95f,
                    onValueChange = { onSetTextPosition(it, config.textBlockY) }
                )
                ThumbnailLabeledSliderRow(
                    label = "উপরে ↕ নিচে (Y)",
                    valueText = "${(config.textBlockY * 100).roundToInt()}%",
                    value = config.textBlockY,
                    range = 0.08f..0.94f,
                    onValueChange = { onSetTextPosition(config.textBlockX, it) }
                )
            }
        }

        // 2. Photo Framing & Cinematic Pop
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ছবির জুম, কনট্রাস্ট ও ডার্ক ভিনিয়েট",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ThumbnailLabeledSliderRow(
                    label = "ফটো জুম",
                    valueText = "${"%.2f".format(config.photoZoom)}x",
                    value = config.photoZoom,
                    range = 1.0f..1.9f,
                    onValueChange = onSetPhotoZoom
                )
                if (config.photoZoom > 1.02f) {
                    ThumbnailLabeledSliderRow(
                        label = "ছবি ডানে-বামে",
                        valueText = "${(config.photoOffsetX * 100).roundToInt()}%",
                        value = config.photoOffsetX,
                        range = 0f..1f,
                        onValueChange = { onSetPhotoOffset(it, config.photoOffsetY) }
                    )
                    ThumbnailLabeledSliderRow(
                        label = "ছবি উপরে-নিচে",
                        valueText = "${(config.photoOffsetY * 100).roundToInt()}%",
                        value = config.photoOffsetY,
                        range = 0f..1f,
                        onValueChange = { onSetPhotoOffset(config.photoOffsetX, it) }
                    )
                }
                ThumbnailLabeledSliderRow(
                    label = "সিনেমা কনট্রাস্ট",
                    valueText = "${(config.photoContrast * 100).roundToInt()}%",
                    value = config.photoContrast,
                    range = 0.85f..1.40f,
                    onValueChange = onSetPhotoContrast
                )
                ThumbnailLabeledSliderRow(
                    label = "কালার ভাইব্রেন্স",
                    valueText = "${(config.photoSaturation * 100).roundToInt()}%",
                    value = config.photoSaturation,
                    range = 0.55f..1.45f,
                    onValueChange = onSetPhotoSaturation
                )
                ThumbnailLabeledSliderRow(
                    label = "ডার্ক ভিনিয়েট (লেখা স্পষ্ট করতে)",
                    valueText = "${(config.vignetteIntensity * 100).roundToInt()}%",
                    value = config.vignetteIntensity,
                    range = 0f..0.75f,
                    onValueChange = onSetVignette
                )
            }
        }

        // 3. Channel Translucent Watermark
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "চ্যানেল ওয়াটারমার্ক (ঐচ্ছিক)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = config.watermarkText,
                    onValueChange = onSetWatermarkText,
                    label = { Text("চ্যানেলের নাম / লোগো টেক্সট") },
                    placeholder = { Text("যেমন: @MovieExplainBD") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (config.watermarkText.isNotBlank()) {
                    ThumbnailColorSwatchRow(
                        label = "ওয়াটারমার্ক কালার",
                        colors = ThumbnailColorPalettes.textColors.take(8),
                        selectedColor = config.watermarkColor,
                        onSelect = onSetWatermarkColor
                    )
                    ThumbnailLabeledSliderRow(
                        label = "স্বচ্ছতা (Opacity)",
                        valueText = "${(config.watermarkAlpha * 100).roundToInt()}%",
                        value = config.watermarkAlpha,
                        range = 0.15f..1.0f,
                        onValueChange = onSetWatermarkAlpha
                    )
                }
            }
        }

        // 4. HD Export CTA Card
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "YouTube HD এক্সপোর্ট (1280 × 720 PNG)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSaveHd,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("thumb_export_hd_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSaving) "সেভ হচ্ছে..." else "গ্যালারিতে সেভ (HD)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onShareHd,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp)
                            .testTag("thumb_share_hd_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("শেয়ার", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetMiniThumbCard(
    preset: ThumbnailPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BrandEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(126.dp)
            .testTag("thumb_preset_${preset.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Mini 16:9 visual diagram mimicking the exact layout & colors!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF171D2A))
                    .then(
                        if (preset.borderEnabled) {
                            Modifier.border(
                                width = 2.dp,
                                color = Color(preset.borderColor),
                                shape = RoundedCornerShape(8.dp)
                            )
                        } else Modifier
                    )
                    .padding(4.dp)
            ) {
                when (preset.layout) {
                    ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM -> {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.92f)
                                .padding(bottom = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(Color(preset.box1BgColor))
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "বাম বার",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(preset.box1TextColor),
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(Color(preset.box2BgColor))
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "ডান বার",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(preset.box2TextColor),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    ThumbnailLayoutStyle.STACKED_BAR_BOTTOM_LEFT,
                    ThumbnailLayoutStyle.STACKED_BAR_TOP_LEFT -> {
                        val align = if (preset.layout == ThumbnailLayoutStyle.STACKED_BAR_TOP_LEFT) {
                            Alignment.TopStart
                        } else Alignment.BottomStart
                        Column(
                            modifier = Modifier
                                .align(align)
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color(preset.box1BgColor))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "১ম লাইন বার",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(preset.box1TextColor),
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(Color(preset.box2BgColor))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "২য় লাইন আরও বড়",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(preset.box2TextColor),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    ThumbnailLayoutStyle.HORROR_HERO_LEFT,
                    ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> {
                        val align = if (preset.layout == ThumbnailLayoutStyle.HORROR_HERO_LEFT) {
                            Alignment.CenterStart
                        } else Alignment.CenterEnd
                        Column(
                            modifier = Modifier
                                .align(align)
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            val isDarkKicker = AndroidColor.red(preset.box1TextColor) < 40 &&
                                AndroidColor.green(preset.box1TextColor) < 40 &&
                                AndroidColor.blue(preset.box1TextColor) < 40
                            Text(
                                text = preset.sampleLine1.replace('\n', ' ').take(9),
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkKicker) Color(0xFFCBD5E1) else Color(preset.box1TextColor),
                                maxLines = 1
                            )
                            Text(
                                text = preset.sampleLine2.take(6),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(preset.box2TextColor),
                                lineHeight = 16.sp,
                                maxLines = 1
                            )
                        }
                        if (preset.showCornerBadge) {
                            Text(
                                text = preset.cornerBadgeTop,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFFEA00),
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                    }

                    ThumbnailLayoutStyle.CINEMA_DUAL_BOTTOM -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "অভিশপ্ত বাড়ির",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(preset.box1TextColor),
                                maxLines = 1
                            )
                            Text(
                                text = "ভয়ংকর রহস্য!",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(preset.box2TextColor),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Text(
                text = preset.bengaliName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun ThumbnailColorSwatchRow(
    label: String,
    colors: List<Pair<String, Int>>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(colors, key = { it.first }) { (name, colorInt) ->
                val isTransparent = AndroidColor.alpha(colorInt) == 0
                val selected = selectedColor == colorInt
                val isBright = !isTransparent &&
                    (AndroidColor.red(colorInt) * 0.299 +
                        AndroidColor.green(colorInt) * 0.587 +
                        AndroidColor.blue(colorInt) * 0.114) > 160
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isTransparent) MaterialTheme.colorScheme.surfaceContainerHighest
                            else Color(colorInt)
                        )
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onSelect(colorInt) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isTransparent) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = name,
                            tint = if (selected) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = name,
                            tint = if (isBright) Color.Black else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThumbnailLabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldSuccess
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BrandEmerald,
                activeTrackColor = BrandEmerald
            ),
            modifier = Modifier.height(30.dp)
        )
    }
}
