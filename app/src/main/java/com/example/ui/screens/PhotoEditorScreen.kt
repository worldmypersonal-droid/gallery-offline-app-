package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.CropAspect
import com.example.data.local.EditTransformSpec
import com.example.data.local.FilterPreset
import com.example.data.local.MediaItemEntity
import com.example.data.local.buildColorMatrix
import java.io.File

private enum class EditorTab(val label: String) {
    FILTERS("Filters"),
    ADJUST("Adjust"),
    CROP("Crop & Rotate")
}

@Composable
fun PhotoEditorScreen(
    item: MediaItemEntity,
    isSaving: Boolean,
    onCancel: () -> Unit,
    onSave: (EditTransformSpec, Boolean) -> Unit
) {
    BackHandler(onBack = onCancel)

    var spec by remember { mutableStateOf(EditTransformSpec()) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val composeColorMatrix = remember(spec) {
        val androidMatrix = buildColorMatrix(spec)
        ColorMatrix(androidMatrix.array)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0F11))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Editor Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("editor_cancel_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = Color.White)
            }

            TextButton(
                onClick = { spec = EditTransformSpec() },
                enabled = spec != EditTransformSpec() && !isSaving
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White.copy(alpha = 0.85f))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset", color = Color.White.copy(alpha = 0.85f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSave(spec, false) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("editor_overwrite_button")
                ) {
                    Text("Save", color = Color.White)
                }
                Button(
                    onClick = { onSave(spec, true) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("editor_save_copy_button")
                ) {
                    Text("Save copy")
                }
            }
        }

        // Live Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewModifier = if (spec.cropAspect.ratio != null) {
                Modifier
                    .aspectRatio(spec.cropAspect.ratio!!)
                    .clip(RoundedCornerShape(8.dp))
            } else {
                Modifier.fillMaxSize()
            }

            AsyncImage(
                model = File(item.filePath),
                contentDescription = "Editing preview",
                contentScale = if (spec.cropAspect.ratio != null) ContentScale.Crop else ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(composeColorMatrix),
                modifier = previewModifier.graphicsLayer {
                    rotationZ = spec.rotationDegrees.toFloat()
                    scaleX = if (spec.flipHorizontal) -1f else 1f
                }
            )
        }

        // Editor Controls Panel
        Surface(
            color = Color(0xFF1A1C1F),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                ) {
                    EditorTab.entries.forEachIndexed { idx, tab ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(tab.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (EditorTab.entries[selectedTab]) {
                    EditorTab.FILTERS -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(FilterPreset.entries) { preset ->
                                val selected = spec.filterPreset == preset
                                val previewMatrix = remember(preset) {
                                    ColorMatrix(buildColorMatrix(EditTransformSpec(filterPreset = preset)).array)
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { spec = spec.copy(filterPreset = preset) }
                                        .padding(4.dp)
                                        .testTag("filter_${preset.name.lowercase()}")
                                ) {
                                    AsyncImage(
                                        model = File(item.filePath),
                                        contentDescription = preset.label,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(previewMatrix),
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.DarkGray)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    EditorTab.ADJUST -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EditorSlider(
                                label = "Brightness",
                                value = spec.brightness,
                                range = -80f..80f,
                                onValueChange = { spec = spec.copy(brightness = it) }
                            )
                            EditorSlider(
                                label = "Contrast",
                                value = spec.contrast,
                                range = 0.6f..1.6f,
                                onValueChange = { spec = spec.copy(contrast = it) }
                            )
                            EditorSlider(
                                label = "Saturation",
                                value = spec.saturation,
                                range = 0f..2f,
                                onValueChange = { spec = spec.copy(saturation = it) }
                            )
                            EditorSlider(
                                label = "Warmth",
                                value = spec.warmth,
                                range = -45f..45f,
                                onValueChange = { spec = spec.copy(warmth = it) }
                            )
                        }
                    }

                    EditorTab.CROP -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        spec = spec.copy(rotationDegrees = (spec.rotationDegrees - 90) % 360)
                                    }
                                ) {
                                    Icon(Icons.Filled.RotateLeft, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Rotate L", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        spec = spec.copy(rotationDegrees = (spec.rotationDegrees + 90) % 360)
                                    }
                                ) {
                                    Icon(Icons.Filled.RotateRight, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Rotate R", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        spec = spec.copy(flipHorizontal = !spec.flipHorizontal)
                                    }
                                ) {
                                    Icon(Icons.Filled.Flip, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Flip", color = Color.White)
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(CropAspect.entries) { aspect ->
                                    FilterChip(
                                        selected = spec.cropAspect == aspect,
                                        onClick = { spec = spec.copy(cropAspect = aspect) },
                                        label = { Text(aspect.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            labelColor = Color.White,
                                            selectedLabelColor = Color.Black,
                                            selectedContainerColor = Color.White
                                        )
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

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.width(82.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
