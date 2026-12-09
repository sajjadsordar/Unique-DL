package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomFontItem
import com.example.data.model.SavedThumbnailProject
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailColorPalettes
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ErrorRed
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive Extra Custom Text Layers Manager (works on Horror templates AND every other layout).
 * Users can add unlimited separate Bengali text layers with independent font, color, optional box,
 * rotation, size, outline, and direct finger dragging on the sticky preview.
 */
@Composable
fun ExtraTextLayersCard(
    layers: List<ThumbnailExtraTextLayer>,
    selectedLayerId: String?,
    customFonts: List<CustomFontItem>,
    onAddLayer: (String) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onUpdateLayer: (String, (ThumbnailExtraTextLayer) -> ThumbnailExtraTextLayer) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onActivateDragForLayer: (String) -> Unit
) {
    val selectedLayer = remember(layers, selectedLayerId) {
        layers.firstOrNull { it.id == selectedLayerId }
    }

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
                        text = "আলাদা টেক্সট লেয়ার যোগ করুন (${layers.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "হরর বা যেকোনো ডিজাইনে যত খুশি আলাদা বাংলা লেখা বসান",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = { onAddLayer("নতুন লেখা") },
                    shape = RoundedCornerShape(11.dp),
                    color = BrandEmerald,
                    modifier = Modifier.testTag("thumb_add_extra_text_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add text layer",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "টেক্সট যোগ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Quick 1-tap preset extra tags
            val quickTags = remember {
                listOf("ভয়ংকর সত্য ঘটনা", "পর্ব ০১", "১৮+ হরর", "থাই মুভি", "অভিশপ্ত রাত")
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickTags) { tag ->
                    Surface(
                        onClick = { onAddLayer(tag) },
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "+ $tag",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (layers.isNotEmpty()) {
                // Layer selector chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(layers, key = { it.id }) { layer ->
                        val isSelected = layer.id == selectedLayer?.id
                        val shortLabel = layer.text.replace('\n', ' ').trim().take(16).ifBlank { "খালি লেখা" }
                        Surface(
                            onClick = { onSelectLayer(if (isSelected) null else layer.id) },
                            shape = RoundedCornerShape(11.dp),
                            color = if (isSelected) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("thumb_extra_layer_chip_${layer.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 5.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteLayer(layer.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete layer",
                                        tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full editor for currently selected extra text layer
            if (selectedLayer != null) {
                HorizontalDivider(
                    thickness = 0.7.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onActivateDragForLayer(selectedLayer.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "প্রিভিউতে টেনে সরান",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        }
                    }
                    Surface(
                        onClick = { onDuplicateLayer(selectedLayer.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicate",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "কপি",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        onClick = { onDeleteLayer(selectedLayer.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = ErrorRed.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete layer",
                            tint = ErrorRed,
                            modifier = Modifier.padding(7.dp).size(15.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = selectedLayer.text,
                    onValueChange = { txt ->
                        onUpdateLayer(selectedLayer.id) { it.copy(text = txt) }
                    },
                    label = { Text("আলাদা লেয়ারের বাংলা লেখা") },
                    placeholder = { Text("যেকোনো বাংলা লেখা লিখুন...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumb_extra_layer_text_input")
                )

                // Font selector for this layer
                Text(
                    text = "এই লেখার ফন্ট",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(customFonts, key = { "el_cf_${it.filePath}" }) { cf ->
                        val active = selectedLayer.customFontPath == cf.filePath
                        Surface(
                            onClick = {
                                onUpdateLayer(selectedLayer.id) { it.copy(customFontPath = cf.filePath) }
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (active) BrandEmerald else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = cf.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                    items(ThumbnailBanglaFont.entries, key = { "el_f_${it.name}" }) { font ->
                        val active = selectedLayer.customFontPath == null && selectedLayer.font == font
                        val family = remember(font.fontRes) { FontFamily(Font(font.fontRes)) }
                        Surface(
                            onClick = {
                                onUpdateLayer(selectedLayer.id) { it.copy(font = font, customFontPath = null) }
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) BrandEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (active) BrandEmerald else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = font.bengaliName,
                                fontFamily = family,
                                fontSize = 12.sp,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                ThumbnailColorSwatchRow(
                    label = "লেখার কালার",
                    colors = ThumbnailColorPalettes.textColors,
                    selectedColor = selectedLayer.textColor,
                    onSelect = { color ->
                        onUpdateLayer(selectedLayer.id) { it.copy(textColor = color) }
                    }
                )

                ThumbnailColorSwatchRow(
                    label = "অটো-ফিট ব্যাকগ্রাউন্ড বক্স (ঐচ্ছিক)",
                    colors = ThumbnailColorPalettes.boxColors,
                    selectedColor = selectedLayer.bgColor,
                    onSelect = { color ->
                        onUpdateLayer(selectedLayer.id) { it.copy(bgColor = color) }
                    }
                )

                ThumbnailLabeledSliderRow(
                    label = "সাইজ",
                    valueText = "${(selectedLayer.sizeScale * 100).roundToInt()}%",
                    value = selectedLayer.sizeScale,
                    range = 0.50f..2.60f,
                    onValueChange = { v ->
                        onUpdateLayer(selectedLayer.id) { it.copy(sizeScale = v) }
                    }
                )

                ThumbnailLabeledSliderRow(
                    label = "বাঁকানো (Rotation)",
                    valueText = "${selectedLayer.rotationDeg.roundToInt()}°",
                    value = selectedLayer.rotationDeg,
                    range = -25f..25f,
                    onValueChange = { deg ->
                        onUpdateLayer(selectedLayer.id) { it.copy(rotationDeg = deg) }
                    }
                )

                ThumbnailLabeledSliderRow(
                    label = "ডানে ↔ বামে (X)",
                    valueText = "${(selectedLayer.x * 100).roundToInt()}%",
                    value = selectedLayer.x,
                    range = 0.05f..0.95f,
                    onValueChange = { nx ->
                        onUpdateLayer(selectedLayer.id) { it.copy(x = nx) }
                    }
                )

                ThumbnailLabeledSliderRow(
                    label = "উপরে ↕ নিচে (Y)",
                    valueText = "${(selectedLayer.y * 100).roundToInt()}%",
                    value = selectedLayer.y,
                    range = 0.06f..0.94f,
                    onValueChange = { ny ->
                        onUpdateLayer(selectedLayer.id) { it.copy(y = ny) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "কালো আউটলাইন বর্ডার",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = selectedLayer.outlineEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateLayer(selectedLayer.id) { it.copy(outlineEnabled = enabled) }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandEmerald)
                    )
                }
            }
        }
    }
}

/**
 * TAB 4: Permanent Saved Thumbnail Projects & Portable `.udlthumb` File Export/Import on Phone.
 */
@Composable
fun ThumbnailProjectsTab(
    activeProjectId: String?,
    activeProjectTitle: String,
    defaultTitleHint: String,
    savedProjects: List<SavedThumbnailProject>,
    isSavingProject: Boolean,
    onProjectTitleChange: (String) -> Unit,
    onSaveProject: (saveAsNewCopy: Boolean) -> Unit,
    onExportProjectFileToDownloads: () -> Unit,
    onPickProjectFileToImport: () -> Unit,
    onLoadProject: (String) -> Unit,
    onExportSavedProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Save Current Design as Permanent Project File
        SaasCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrandEmerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderSpecial,
                            contentDescription = null,
                            tint = BrandEmerald,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "স্থায়ী প্রজেক্ট ফাইল সেভ করুন",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "সব ফন্ট, কালার, আলাদা লেখা ও ছবিসহ ফাইল আকারে ফোনে থেকে যাবে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = activeProjectTitle,
                    onValueChange = onProjectTitleChange,
                    label = { Text("প্রজেক্ট ফাইলের নাম") },
                    placeholder = { Text(defaultTitleHint.ifBlank { "যেমন: অভিশপ্ত কবর টেমপ্লেট" }) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumb_project_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveProject(false) },
                        enabled = !isSavingProject,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("thumb_save_project_btn")
                    ) {
                        if (isSavingProject) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeProjectId != null) "আপডেট সেভ" else "স্থায়ী সেভ",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onExportProjectFileToDownloads,
                        enabled = !isSavingProject,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("thumb_export_udlthumb_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "ফোন ফাইল সেভ",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                if (activeProjectId != null) {
                    OutlinedButton(
                        onClick = { onSaveProject(true) },
                        enabled = !isSavingProject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("নতুন কপি হিসেবে আরেকটি প্রজেক্ট সেভ করুন", fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedButton(
                    onClick = onPickProjectFileToImport,
                    enabled = !isSavingProject,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("thumb_import_udlthumb_btn")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ফোন স্টোরেজ থেকে প্রজেক্ট খুলুন (.udlthumb)",
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "টিপস: \"ফোন ফাইল সেভ\" দিলে আপনার ফোনের Downloads/UniqueDL_Projects ফোল্ডারে চিরস্থায়ী .udlthumb ফাইল সেভ হবে, যেটা পরে যেকোনো সময় ওপেন করে শুধু লেখা বা ছবি পাল্টে নতুন থাম্বনেইল বানাতে পারবেন।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }

        // 2. Saved Projects Gallery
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
                        text = "আমার সেভ করা প্রজেক্ট (${savedProjects.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "১-ট্যাপে এডিট করুন",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandEmerald
                    )
                }

                if (savedProjects.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderSpecial,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "এখনো কোনো প্রজেক্ট ফাইল সেভ করা হয়নি",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "উপরের \"স্থায়ী সেভ\" বা \"ফোন ফাইল সেভ\" বাটনে ট্যাপ করলে আপনার ডিজাইন সবসময়ের জন্য ফাইল হয়ে সেভ থাকবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    savedProjects.forEach { project ->
                        val isCurrent = project.id == activeProjectId
                        SavedProjectRowCard(
                            project = project,
                            isCurrent = isCurrent,
                            dateLabel = dateFmt.format(Date(project.updatedAtMs)),
                            onLoad = { onLoadProject(project.id) },
                            onExport = { onExportSavedProject(project.id) },
                            onDelete = { onDeleteProject(project.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedProjectRowCard(
    project: SavedThumbnailProject,
    isCurrent: Boolean,
    dateLabel: String,
    onLoad: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val previewBmp = remember(project.previewPath, project.updatedAtMs) {
        project.previewPath?.let { path ->
            val f = File(path)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(path) }.getOrNull() else null
        }
    }

    Surface(
        onClick = onLoad,
        shape = RoundedCornerShape(15.dp),
        color = if (isCurrent) BrandEmerald.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) BrandEmerald else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("thumb_saved_project_${project.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF141923)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp.asImageBitmap(),
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        tint = BrandEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(project.layoutName)
                        if (project.extraLayerCount > 0) append(" • +${project.extraLayerCount} লেখা")
                        if (project.hasPhoto) append(" • ছবি")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = BrandEmerald,
                    maxLines = 1
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onLoad,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Open project",
                        tint = BrandEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onExport,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Export project file",
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete project",
                        tint = ErrorRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
