package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BannerBgStyle
import com.example.data.model.FrameDividerStyle
import com.example.data.model.PartExportState
import com.example.data.model.VideoFramePalettes
import com.example.data.model.VideoFramePreset
import com.example.data.model.VideoFrameRatio
import com.example.data.model.VideoPartPlan
import com.example.data.model.VideoSplitMode
import com.example.data.model.WatermarkCorner
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import com.example.ui.viewmodel.VideoSplitterUiState
import com.example.util.NewsCardFontStyle
import com.example.util.VideoPartEngine
import java.io.File
import kotlin.math.roundToInt

/**
 * Tab 1: Frame Ratio, 8 Viral Facebook Presets, 6 Bundled Bengali Fonts,
 * Independent Top/Bottom Bar Colors, Text Colors, Patterns, Dividers, Watermark & Sliders.
 */
@Composable
fun FrameAndStyleTabContent(
    uiState: VideoSplitterUiState,
    onSelectRatio: (VideoFrameRatio) -> Unit,
    onApplyPreset: (VideoFramePreset) -> Unit,
    onSelectFont: (NewsCardFontStyle) -> Unit,
    onImportCustomFontClick: () -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onSetTopBarColor: (Int) -> Unit,
    onSetBottomBarColor: (Int) -> Unit,
    onSetTopTextColor: (Int) -> Unit,
    onSetBottomTextColor: (Int) -> Unit,
    onSetBgStyle: (BannerBgStyle) -> Unit,
    onSetDividerStyle: (FrameDividerStyle) -> Unit,
    onToggleOutline: (Boolean) -> Unit,
    onTogglePartBadge: (Boolean) -> Unit,
    onSetPartBadgePosition: (Float, Float) -> Unit,
    onSetBarHeightScale: (Float) -> Unit,
    onSetTextScale: (Float) -> Unit,
    onSetVideoZoom: (Float) -> Unit,
    onSetWatermark: (String) -> Unit,
    onSetWatermarkCorner: (WatermarkCorner) -> Unit,
    onSetWatermarkColor: (Int) -> Unit,
    onSetWatermarkAlpha: (Float) -> Unit
) {
    val style = uiState.frameStyle

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Output Frame Aspect Ratio
        SaasCard(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeaderTitle("ফ্রেম সাইজ (Frame Ratio)")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoFrameRatio.entries.forEach { ratio ->
                        val selected = style.ratio == ratio
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectRatio(ratio) },
                            label = {
                                Text(
                                    text = ratio.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandCrimson,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("ratio_chip_${ratio.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (style.ratio != VideoFrameRatio.ORIGINAL_NO_FRAME) {
            // 2. 8 Viral Facebook Frame Presets (matching user's 5 screenshots + bonus cinema presets)
            SaasCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeaderTitle("ভাইরাল ফ্রেম থিম (8টি প্রিসেট)")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VideoFramePreset.entries.forEach { preset ->
                            val isSelected = style.preset == preset
                            PresetMiniFrameCard(
                                preset = preset,
                                selected = isSelected,
                                onClick = { onApplyPreset(preset) }
                            )
                        }
                    }
                }
            }

            // 3. 10 Bundled Bengali Fonts (Live Preview) + Custom .TTF/.OTF Importer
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
                        SectionHeaderTitle("বাংলা ফন্ট (10টি ফন্ট + নিজের .TTF)")
                        Surface(
                            onClick = onImportCustomFontClick,
                            shape = RoundedCornerShape(10.dp),
                            color = BrandAmber.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("import_custom_font_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Import TTF Font", tint = BrandAmber, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "নিজের ফন্ট",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandAmber
                                )
                            }
                        }
                    }

                    // User's saved custom .ttf/.otf fonts (if any)
                    if (uiState.customFonts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.customFonts.forEach { custom ->
                                val selected = style.customFontPath == custom.filePath
                                Surface(
                                    onClick = { onSelectCustomFont(custom.filePath) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) BrandAmber else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) Color.White.copy(alpha = 0.7f) else BrandAmber.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = custom.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Delete custom font",
                                            tint = if (selected) Color.Black.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clickable { onDeleteCustomFont(custom.filePath) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 10 Built-in Bengali Fonts rendered in their actual FontFamily!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewsCardFontStyle.entries.forEach { font ->
                            val selected = style.customFontPath == null && style.fontStyle == font
                            val previewFamily = FontFamily(Font(font.fontRes))
                            Surface(
                                onClick = { onSelectFont(font) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) BrandCrimson else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (selected) BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)) else null,
                                modifier = Modifier.testTag("video_font_${font.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = font.bengaliName,
                                        fontFamily = previewFamily,
                                        fontSize = 14.sp,
                                        fontWeight = if (font.preferBoldHeadline) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = font.englishName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Custom Bar Colors & Text Colors (Top & Bottom independently!)
            SaasCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeaderTitle("উপর ও নিচের ব্যাকগ্রাউন্ড ও লেখার কালার")

                    ColorSwatchRow(
                        label = "উপরের বার কালার (Top Bar)",
                        palette = VideoFramePalettes.barColors,
                        selectedColor = style.topBarColor,
                        onSelect = onSetTopBarColor
                    )
                    ColorSwatchRow(
                        label = "নিচের বার কালার (Bottom Bar)",
                        palette = VideoFramePalettes.barColors,
                        selectedColor = style.bottomBarColor,
                        onSelect = onSetBottomBarColor
                    )
                    ColorSwatchRow(
                        label = "উপরের লেখার কালার (Top Text)",
                        palette = VideoFramePalettes.textColors,
                        selectedColor = style.topTextColor,
                        onSelect = onSetTopTextColor
                    )
                    ColorSwatchRow(
                        label = "নিচের লেখার কালার (Bottom Text)",
                        palette = VideoFramePalettes.textColors,
                        selectedColor = style.bottomTextColor,
                        onSelect = onSetBottomTextColor
                    )
                }
            }

            // 5. Banner Background Style, Divider Line, Outline & Sliders
            SaasCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeaderTitle("বর্ডার, প্যাটার্ন, সাইজ ও ওয়াটারমার্ক")

                    // Background texture style
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BannerBgStyle.entries.forEach { bg ->
                            val sel = style.bgStyle == bg
                            FilterChip(
                                selected = sel,
                                onClick = { onSetBgStyle(bg) },
                                label = { Text(bg.bengaliName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandCrimson,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Divider line style
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FrameDividerStyle.entries.forEach { div ->
                            val sel = style.dividerStyle == div
                            FilterChip(
                                selected = sel,
                                onClick = { onSetDividerStyle(div) },
                                label = { Text("Line: ${div.label}", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandAmber,
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }

                    // Outline & Part Badge switches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "লেখায় বোল্ড আউটলাইন (Text Stroke)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "গাঢ় কালো বর্ডার দিয়ে বাংলা লেখা ফুটিয়ে তোলে",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = style.textOutlineEnabled,
                            onCheckedChange = onToggleOutline
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "পর্ব ব্যাজ দেখান (পর্ব ১, পর্ব ২…)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "ডানে, বামে, উপরে বা নিচে যেকোনো জায়গায় সরান",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = style.showPartBadge,
                            onCheckedChange = onTogglePartBadge
                        )
                    }

                    // Free-Positioning Controls for "পর্ব ১" Badge (Quick Presets + X/Y Sliders)
                    if (style.showPartBadge) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "পর্ব ব্যাজ ফ্রি পজিশন (উপরের প্রিভিউতে ড্র্যাগও করতে পারবেন)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandAmber
                                )

                                // Quick 1-tap corner/center presets
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val presets = listOf(
                                        Triple("উপর-বাম", 0.03f, 0.21f),
                                        Triple("উপর-ডান", 0.97f, 0.21f),
                                        Triple("নিচ-বাম", 0.03f, 0.79f),
                                        Triple("নিচ-ডান", 0.97f, 0.79f),
                                        Triple("মাঝখান", 0.50f, 0.50f)
                                    )
                                    presets.forEach { (label, px, py) ->
                                        val isNear = kotlin.math.abs(style.partBadgeX - px) < 0.06f &&
                                            kotlin.math.abs(style.partBadgeY - py) < 0.06f
                                        Surface(
                                            onClick = { onSetPartBadgePosition(px, py) },
                                            shape = RoundedCornerShape(99.dp),
                                            color = if (isNear) BrandCrimson else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isNear) BrandCrimson else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier.testTag("badge_preset_$label")
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isNear) Color.White else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                // Horizontal X slider (Left <-> Right)
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "বাম ↔ ডান (Horizontal)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${(style.partBadgeX * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandCrimson,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = style.partBadgeX,
                                        onValueChange = { nx -> onSetPartBadgePosition(nx, style.partBadgeY) },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = BrandCrimson,
                                            activeTrackColor = BrandCrimson
                                        ),
                                        modifier = Modifier.testTag("part_badge_x_slider")
                                    )
                                }

                                // Vertical Y slider (Top <-> Bottom)
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "উপর ↕ নিচ (Vertical)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${(style.partBadgeY * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandCrimson,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = style.partBadgeY,
                                        onValueChange = { ny -> onSetPartBadgePosition(style.partBadgeX, ny) },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = BrandCrimson,
                                            activeTrackColor = BrandCrimson
                                        ),
                                        modifier = Modifier.testTag("part_badge_y_slider")
                                    )
                                }
                            }
                        }
                    }

                    // Slim Bar Height Slider (chikon <-> medium <-> tall)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("উপর-নিচের বার উচ্চতা (চিকন / বড়)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = when {
                                    style.barHeightScale < 0.88f -> "খুব চিকন"
                                    style.barHeightScale <= 1.12f -> "পারফেক্ট চিকন"
                                    else -> "বড় বার"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = style.barHeightScale,
                            onValueChange = onSetBarHeightScale,
                            valueRange = 0.72f..1.45f,
                            colors = SliderDefaults.colors(thumbColor = BrandCrimson, activeTrackColor = BrandCrimson),
                            modifier = Modifier.testTag("bar_height_slider")
                        )
                    }

                    // Text size slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("লেখার সাইজ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("${(style.textScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = BrandCrimson)
                        }
                        Slider(
                            value = style.textScale,
                            onValueChange = onSetTextScale,
                            valueRange = 0.75f..1.30f,
                            colors = SliderDefaults.colors(thumbColor = BrandCrimson, activeTrackColor = BrandCrimson)
                        )
                    }

                    // Video zoom slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("ভিডিও জুম (ফ্রেম ফিট)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("${String.format("%.2f", style.videoZoom)}x", style = MaterialTheme.typography.labelMedium, color = BrandCrimson)
                        }
                        Slider(
                            value = style.videoZoom,
                            onValueChange = onSetVideoZoom,
                            valueRange = 1.0f..1.30f,
                            colors = SliderDefaults.colors(thumbColor = BrandCrimson, activeTrackColor = BrandCrimson)
                        )
                    }

                    // Custom Watermark with Color Picker & Transparent Overlay Opacity Effect
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "কাস্টম ওয়াটারমার্ক (রং ও স্বচ্ছ ওভারলে ইফেক্ট)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = style.pageWatermark,
                                onValueChange = onSetWatermark,
                                label = { Text("পেইজ ওয়াটারমার্ক (যেমন: Cine Recaps BD)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("watermark_input"),
                                shape = RoundedCornerShape(14.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                WatermarkCorner.entries.forEach { corner ->
                                    val sel = style.watermarkCorner == corner
                                    FilterChip(
                                        selected = sel,
                                        onClick = { onSetWatermarkCorner(corner) },
                                        label = { Text(corner.label, fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BrandCrimson,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("watermark_corner_${corner.name.lowercase()}")
                                    )
                                }
                            }

                            if (style.watermarkCorner != WatermarkCorner.HIDDEN) {
                                ColorSwatchRow(
                                    label = "ওয়াটারমার্ক লেখার রং (Watermark Color)",
                                    palette = VideoFramePalettes.watermarkColors,
                                    selectedColor = style.watermarkColor,
                                    onSelect = onSetWatermarkColor
                                )

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "স্বচ্ছ ওভারলে ইফেক্ট (Transparency)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val pct = (style.watermarkAlpha * 100).roundToInt()
                                        Text(
                                            text = when {
                                                pct <= 40 -> "$pct% হালকা স্বচ্ছ"
                                                pct <= 70 -> "$pct% পারফেক্ট ওভারলে"
                                                else -> "$pct% গাঢ়"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BrandAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = style.watermarkAlpha,
                                        onValueChange = onSetWatermarkAlpha,
                                        valueRange = 0.15f..1.0f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = BrandAmber,
                                            activeTrackColor = BrandAmber
                                        ),
                                        modifier = Modifier.testTag("watermark_alpha_slider")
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

/**
 * Tab 2: Split Mode (Auto 3-4m / Fixed / Custom), Smart Silence Cut, Hook Intro Toggle,
 * AI Analyze All Parts CTA, and Interactive Part Cards with Hook Start Slider & Individual Export.
 */
@Composable
fun PartsAndHooksTabContent(
    uiState: VideoSplitterUiState,
    onSelectSplitMode: (VideoSplitMode) -> Unit,
    onCustomMinutesChange: (Float) -> Unit,
    onToggleSilenceCut: (Boolean) -> Unit,
    onToggleGlobalHook: (Boolean) -> Unit,
    onSelectHookDuration: (Int) -> Unit,
    onAnalyzeAllHooksAi: () -> Unit,
    onSelectPart: (Int) -> Unit,
    onTogglePartHook: (Int, Boolean) -> Unit,
    onUpdatePartHookStart: (Int, Long) -> Unit,
    onPreviewHookClip: (Int) -> Unit,
    onExportSinglePart: (Int) -> Unit,
    onSharePart: (VideoPartPlan) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SaasCard(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderTitle("পার্ট ডিউরেশন ও স্মার্ট কাট")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoSplitMode.entries.forEach { mode ->
                        val selected = uiState.splitMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSplitMode(mode) },
                            label = { Text(mode.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandCrimson,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("split_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (uiState.splitMode == VideoSplitMode.CUSTOM) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("প্রতি পার্ট সময়", style = MaterialTheme.typography.labelMedium)
                            Text("${String.format("%.1f", uiState.customMinutes)} মিনিট", color = BrandCrimson, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = uiState.customMinutes,
                            onValueChange = onCustomMinutesChange,
                            valueRange = 1.0f..7.0f,
                            steps = 11,
                            colors = SliderDefaults.colors(thumbColor = BrandCrimson, activeTrackColor = BrandCrimson)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("স্মার্ট সাইলেন্স কাট (কথার মাঝে কাটবে না)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("±৮ সেকেন্ডের মধ্যে নীরব পজ খুঁজে পরিষ্কারভাবে পার্ট ভাগ করে", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = uiState.smartSilenceCut, onCheckedChange = onToggleSilenceCut)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("প্রতি পার্টের শুরুতে সাসপেন্স হুক টিজার", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("পার্টের সেরা সিন শুরুতে জুড়ে দিয়ে দর্শক আটকে রাখবে", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = uiState.globalHookIntroEnabled, onCheckedChange = onToggleGlobalHook)
                }

                if (uiState.globalHookIntroEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("হুক সময়:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        listOf(6, 8, 10).forEach { sec ->
                            FilterChip(
                                selected = uiState.hookDurationSec == sec,
                                onClick = { onSelectHookDuration(sec) },
                                label = { Text("${sec}s Hook") }
                            )
                        }
                    }
                }

                // AI Analyze All Parts button
                Button(
                    onClick = onAnalyzeAllHooksAi,
                    enabled = !uiState.isAiAnalyzingHooks && uiState.parts.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandAmber, contentColor = Color.Black),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_analyze_all_parts_btn")
                ) {
                    if (uiState.isAiAnalyzingHooks) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(Modifier.width(8.dp))
                        Text(uiState.aiStatusText ?: "AI বিশ্লেষণ চলছে…", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI দিয়ে সব পার্টের সেরা হুক ও বাংলা হেডলাইন খুঁজুন", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Part Cards
        uiState.parts.forEachIndexed { idx, part ->
            val isSelected = idx == uiState.selectedPartIndex
            PartDetailCard(
                part = part,
                isSelected = isSelected,
                isBusyExport = uiState.isBatchExporting,
                onSelect = { onSelectPart(idx) },
                onToggleHook = { onTogglePartHook(idx, it) },
                onUpdateHookStart = { onUpdatePartHookStart(idx, it) },
                onPreviewHook = { onPreviewHookClip(idx) },
                onExportPart = { onExportSinglePart(idx) },
                onSharePart = { onSharePart(part) }
            )
        }
    }
}

/**
 * Tab 3: Batch Export All Parts Queue with Live Progress, File Naming & Share.
 */
@Composable
fun BatchExportTabContent(
    uiState: VideoSplitterUiState,
    onBaseNameChange: (String) -> Unit,
    onExportAll: () -> Unit,
    onCancelExport: () -> Unit,
    onExportSingle: (Int) -> Unit,
    onSharePart: (VideoPartPlan) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SaasCard(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderTitle("সব পার্ট একসাথে গ্যালারিতে এক্সপোর্ট")
                OutlinedTextField(
                    value = uiState.outputBaseName,
                    onValueChange = onBaseNameChange,
                    label = { Text("ফাইলের নাম (যেমন: Inception_Recap)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_base_name_input")
                )
                Text(
                    text = "সেভ লোকেশন: Gallery → Movies/UniqueDL/${VideoPartEngine.sanitizeBaseName(uiState.outputBaseName)}_Part_01.mp4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (uiState.batchExportSummary != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSuccess.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = uiState.batchExportSummary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldSuccess,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (uiState.isBatchExporting) {
                    OutlinedButton(
                        onClick = onCancelExport,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ErrorRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_export_btn")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = ErrorRed)
                        Spacer(Modifier.width(8.dp))
                        Text("এক্সপোর্ট বন্ধ করুন", color = ErrorRed, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onExportAll,
                        enabled = uiState.parts.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandCrimson, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_all_parts_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("সব ${uiState.parts.size}টি পার্ট গ্যালারিতে সেভ করুন (MP4 HD)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Per-part export status list
        uiState.parts.forEachIndexed { idx, part ->
            SaasCard(cornerRadius = 18.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Part ${part.partIndex}  •  ${VideoPartEngine.formatTimecode(part.startMs)} – ${VideoPartEngine.formatTimecode(part.endMs)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append("আউটপুট: ${VideoPartEngine.formatTimecode(part.totalOutputDurationMs)}")
                                    if (part.hookEnabled) append(" • ${part.hookDurationMs / 1000}s হুকসহ")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        when (val st = part.exportState) {
                            is PartExportState.Idle -> {
                                OutlinedButton(
                                    onClick = { onExportSingle(idx) },
                                    enabled = !uiState.isBatchExporting,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            is PartExportState.Exporting -> {
                                Text(
                                    text = "${st.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandCrimson
                                )
                            }
                            is PartExportState.Saved -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Saved", tint = EmeraldSuccess, modifier = Modifier.size(20.dp))
                                    Surface(
                                        onClick = { onSharePart(part) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = EmeraldSuccess.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = EmeraldSuccess, modifier = Modifier.size(15.dp))
                                            Text("Share", color = EmeraldSuccess, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            is PartExportState.Error -> {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = st.message, tint = ErrorRed)
                            }
                        }
                    }

                    when (val st = part.exportState) {
                        is PartExportState.Exporting -> {
                            LinearProgressIndicator(
                                progress = { (st.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = BrandCrimson
                            )
                        }
                        is PartExportState.Error -> {
                            Text(st.message, style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetMiniFrameCard(
    preset: VideoFramePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BrandCrimson else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(106.dp)
            .testTag("frame_preset_${preset.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Miniature live visual mockup of Top Bar + Video + Bottom Bar!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(17.dp)
                        .background(Color(preset.topBarColor)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("বাংলা টেক্সট", color = Color(preset.topTextColor), fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (preset.dividerStyle != FrameDividerStyle.NONE) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(Color(preset.dividerStyle.lineColor)))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF1F2430)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                }
                if (preset.dividerStyle != FrameDividerStyle.NONE) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(Color(preset.dividerStyle.lineColor)))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(17.dp)
                        .background(Color(preset.bottomBarColor)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("হুক লাইন…", color = Color(preset.bottomTextColor), fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Text(
                text = preset.bengaliName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) BrandCrimson else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    palette: List<Pair<String, Int>>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            palette.forEach { (name, argb) ->
                val isSelected = argb == selectedColor
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) BrandCrimson else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(argb) }
                        .testTag("color_swatch_${name.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val isLight = (0.299 * android.graphics.Color.red(argb) +
                            0.587 * android.graphics.Color.green(argb) +
                            0.114 * android.graphics.Color.blue(argb)) / 255.0 > 0.62
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = name,
                            tint = if (isLight) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartDetailCard(
    part: VideoPartPlan,
    isSelected: Boolean,
    isBusyExport: Boolean,
    onSelect: () -> Unit,
    onToggleHook: (Boolean) -> Unit,
    onUpdateHookStart: (Long) -> Unit,
    onPreviewHook: () -> Unit,
    onExportPart: () -> Unit,
    onSharePart: () -> Unit
) {
    SaasCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 0.dp,
                color = if (isSelected) BrandCrimson else Color.Transparent,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 78.dp, height = 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF14161D)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!part.thumbnailPath.isNullOrBlank()) {
                        AsyncImage(
                            model = File(part.thumbnailPath),
                            contentDescription = "Part ${part.partIndex} preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                    ) {
                        Text(
                            text = VideoPartEngine.formatTimecode(part.mainDurationMs),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Part ${part.partIndex}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (part.isAiSuggested) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = BrandAmber.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "AI Hook",
                                    color = BrandAmber,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${VideoPartEngine.formatTimecode(part.startMs)} – ${VideoPartEngine.formatTimecode(part.endMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = part.hookReasonBn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = part.hookEnabled,
                    onCheckedChange = onToggleHook
                )
            }

            if (part.hookEnabled) {
                val maxHookStart = (part.endMs - part.hookDurationMs).coerceAtLeast(part.startMs + 1_000L)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "হুক সিন শুরু: ${VideoPartEngine.formatTimecode(part.hookStartMs)} (${part.hookDurationMs / 1000}s)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandAmber
                        )
                        Surface(
                            onClick = onPreviewHook,
                            shape = RoundedCornerShape(8.dp),
                            color = BrandAmber.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Hook", tint = BrandAmber, modifier = Modifier.size(14.dp))
                                Text("হুক দেখুন", color = BrandAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Slider(
                        value = part.hookStartMs.toFloat().coerceIn(part.startMs.toFloat(), maxHookStart.toFloat()),
                        onValueChange = { onUpdateHookStart(it.toLong()) },
                        valueRange = part.startMs.toFloat()..maxHookStart.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = BrandAmber, activeTrackColor = BrandAmber)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (val st = part.exportState) {
                    is PartExportState.Exporting -> {
                        LinearProgressIndicator(
                            progress = { (st.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(99.dp)),
                            color = BrandCrimson
                        )
                        Text("${st.progressPercent}%", fontWeight = FontWeight.Bold, color = BrandCrimson)
                    }
                    is PartExportState.Saved -> {
                        OutlinedButton(
                            onClick = onExportPart,
                            enabled = !isBusyExport,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Re-Save", fontSize = 12.sp)
                        }
                        Button(
                            onClick = onSharePart,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color.White),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Share Part ${part.partIndex}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onExportPart,
                            enabled = !isBusyExport,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandCrimson, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Part ${part.partIndex} গ্যালারিতে সেভ করুন", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}
