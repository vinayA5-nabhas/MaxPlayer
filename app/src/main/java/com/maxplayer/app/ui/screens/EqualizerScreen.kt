package com.maxplayer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxplayer.app.data.AppSettings
import com.maxplayer.app.data.EqPreset
import com.maxplayer.app.data.EqPresetCatalog
import com.maxplayer.app.data.ReverbPresetOption
import com.maxplayer.app.ui.components.*
import com.maxplayer.app.ui.theme.MaxGreen
import kotlin.math.roundToInt

/**
 * Full Equalizer UI used both in Settings/Home (fullScreen = true)
 * and overlaid inside the video player (sidePanel = true in landscape, fullScreen in portrait).
 */
@Composable
fun EqualizerPanel(
    settings: AppSettings,
    isSidePanel: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var showAddPresetDialog by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<EqPreset?>(null) }

    val panelBg = if (isSidePanel) Color(0xD90D0F12) else Color(0xFF0A0B0D)
    val bandHeight = if (isSidePanel) 170.dp else 235.dp

    val contentColumn: @Composable ColumnScope.() -> Unit = {
        // Header: <- Equalizer   [On/Off Switch]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                text = "Equalizer",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
            )
            Switch(
                checked = settings.eqEnabled,
                onCheckedChange = { enabled ->
                    onUpdateSettings(settings.copy(eqEnabled = enabled))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaxGreen,
                    checkedTrackColor = MaxGreen.copy(alpha = 0.35f),
                    uncheckedThumbColor = Color(0xFFBDBDBD),
                    uncheckedTrackColor = Color(0xFF3A3D42)
                )
            )
        }

        // Scrollable controls body (dimmed & locked when master toggle is OFF)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .alpha(if (settings.eqEnabled) 1f else 0.42f)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            // Preset Header + Add (+) button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Preset",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                IconButton(
                    enabled = settings.eqEnabled,
                    onClick = { showAddPresetDialog = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Save Custom Preset",
                        tint = Color.White
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Horizontal Scrollable Preset Pills: Custom, Normal, Classical, Dance, Flat, Folk, Heavy Metal, Hip Hop, Jazz, Pop, Rock, Vocal + Saved Custom Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EqPillChip(
                    label = "Custom",
                    selected = settings.eqPresetName == "Custom",
                    enabled = settings.eqEnabled,
                    onClick = {
                        onUpdateSettings(settings.copy(eqPresetName = "Custom"))
                    }
                )
                EqPresetCatalog.builtInPresets.forEach { preset ->
                    EqPillChip(
                        label = preset.name,
                        selected = settings.eqPresetName == preset.name,
                        enabled = settings.eqEnabled,
                        onClick = {
                            onUpdateSettings(
                                settings.copy(
                                    eqPresetName = preset.name,
                                    eqBandLevelsMb = preset.bandsMb
                                )
                            )
                        }
                    )
                }
                settings.eqCustomPresets.forEach { custom ->
                    EqPillChip(
                        label = custom.name,
                        selected = settings.eqPresetName == custom.name,
                        enabled = settings.eqEnabled,
                        onClick = {
                            onUpdateSettings(
                                settings.copy(
                                    eqPresetName = custom.name,
                                    eqBandLevelsMb = custom.bandsMb
                                )
                            )
                        },
                        onLongClick = { presetToDelete = custom }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // 5-Band Vertical Equalizer Sliders with shared 0dB horizontal baseline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                // Horizontal 0dB reference line crossing the center of the 5 vertical tracks
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp + (bandHeight / 2))
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.22f))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EqPresetCatalog.defaultFrequencies.forEachIndexed { idx, freqLabel ->
                        val levelMb = settings.eqBandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
                        val dbInt = (levelMb / 100f).roundToInt()
                        val dbText = if (dbInt > 0) "+${dbInt}dB" else "${dbInt}dB"

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = dbText,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(8.dp))
                            VerticalEqSlider(
                                value = ((levelMb + 1500) / 3000f).coerceIn(0f, 1f),
                                enabled = settings.eqEnabled,
                                height = bandHeight,
                                onValueChange = { frac ->
                                    val snappedDb = ((frac * 30f) - 15f).roundToInt().coerceIn(-15, 15)
                                    val updated = settings.eqBandLevelsMb.toMutableList()
                                    while (updated.size < 5) updated.add(0)
                                    updated[idx] = snappedDb * 100
                                    onUpdateSettings(
                                        settings.copy(
                                            eqPresetName = "Custom",
                                            eqBandLevelsMb = updated
                                        )
                                    )
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = freqLabel,
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.8.dp)
            Spacer(Modifier.height(18.dp))

            // Reverb Section
            Text(
                text = "Reverb",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReverbPresetOption.entries.forEach { option ->
                    EqPillChip(
                        label = option.label,
                        selected = settings.eqReverbPreset == option.androidPreset.toInt(),
                        enabled = settings.eqEnabled,
                        onClick = {
                            onUpdateSettings(settings.copy(eqReverbPreset = option.androidPreset.toInt()))
                        }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Bass Boost Slider (0..1000)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bass Boost",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (settings.eqBassBoost > 0) {
                    Text(
                        text = "${settings.eqBassBoost / 10}%",
                        color = MaxGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            HorizontalEqSlider(
                value = settings.eqBassBoost / 1000f,
                enabled = settings.eqEnabled,
                onValueChange = { frac ->
                    onUpdateSettings(settings.copy(eqBassBoost = (frac * 1000f).roundToInt().coerceIn(0, 1000)))
                }
            )

            Spacer(Modifier.height(20.dp))

            // Virtualizer Slider (0..1000)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Virtualizer",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (settings.eqVirtualizer > 0) {
                    Text(
                        text = "${settings.eqVirtualizer / 10}%",
                        color = MaxGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            HorizontalEqSlider(
                value = settings.eqVirtualizer / 1000f,
                enabled = settings.eqEnabled,
                onValueChange = { frac ->
                    onUpdateSettings(settings.copy(eqVirtualizer = (frac * 1000f).roundToInt().coerceIn(0, 1000)))
                }
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (isSidePanel) {
        // Right-side drawer over landscape video (tap left side of screen to close)
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onClose)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(min = 300.dp, max = 420.dp)
                    .fillMaxWidth(0.46f)
                    .background(panelBg)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom))
                    .pointerInput(Unit) {
                        // Consume all residual touch/drag events after child scrollables & sliders finish
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    },
                content = contentColumn
            )
        }
    } else {
        // Full-screen Equalizer page (Settings, Home menu, or Portrait player)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(panelBg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .pointerInput(Unit) {
                    // Consume all residual touch/drag events so portrait player gestures underneath never trigger
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                },
            content = contentColumn
        )
    }

    // Save New Custom Preset Dialog (+ button)
    if (showAddPresetDialog) {
        var presetName by remember { mutableStateOf("") }
        MaxDialog(
            title = "Save Preset",
            subtitle = "Save your current 5-band curve for quick recall",
            onDismissRequest = { showAddPresetDialog = false },
            footer = {
                MaxDialogSecondaryButton("Cancel") { showAddPresetDialog = false }
                Spacer(Modifier.width(8.dp))
                MaxDialogPrimaryButton(
                    text = "Save",
                    enabled = presetName.trim().let { it.isNotEmpty() && !it.equals("Custom", ignoreCase = true) },
                    onClick = {
                        val trimmed = presetName.trim()
                        val existingFiltered = settings.eqCustomPresets.filterNot { it.name.equals(trimmed, ignoreCase = true) }
                        val newPreset = EqPreset(name = trimmed, bandsMb = settings.eqBandLevelsMb, isCustom = true)
                        onUpdateSettings(
                            settings.copy(
                                eqPresetName = trimmed,
                                eqCustomPresets = existingFiltered + newPreset
                            )
                        )
                        showAddPresetDialog = false
                    }
                )
            }
        ) {
            MaxTextField(
                value = presetName,
                onValueChange = { presetName = it },
                label = "Preset name",
                placeholder = "e.g. Bass Cinema"
            )
        }
    }

    // Delete Custom Preset Confirmation (long-press custom chip)
    presetToDelete?.let { preset ->
        MaxDialog(
            title = "Delete Preset",
            subtitle = "Remove custom preset \"${preset.name}\"?",
            onDismissRequest = { presetToDelete = null },
            footer = {
                MaxDialogSecondaryButton("Cancel") { presetToDelete = null }
                Spacer(Modifier.width(8.dp))
                MaxDialogPrimaryButton(
                    text = "Delete",
                    destructive = true,
                    onClick = {
                        val remaining = settings.eqCustomPresets.filterNot { it.name == preset.name }
                        val nextName = if (settings.eqPresetName == preset.name) "Custom" else settings.eqPresetName
                        onUpdateSettings(
                            settings.copy(
                                eqPresetName = nextName,
                                eqCustomPresets = remaining
                            )
                        )
                        presetToDelete = null
                    }
                )
            }
        ) { }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EqPillChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) MaxGreen else Color(0xFF23252A))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun VerticalEqSlider(
    value: Float,
    enabled: Boolean,
    height: Dp,
    onValueChange: (Float) -> Unit
) {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)

    Box(
        modifier = Modifier
            .width(40.dp)
            .height(height)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    down.consume()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    latestOnChange((1f - down.position.y / h).coerceIn(0f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        latestOnChange((1f - change.position.y / h).coerceIn(0f, 1f))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val thumbR = 7.dp.toPx()
            val trackW = 3.5.dp.toPx()
            val topY = thumbR
            val bottomY = size.height - thumbR
            val usableH = (bottomY - topY).coerceAtLeast(1f)
            val thumbY = bottomY - usableH * value.coerceIn(0f, 1f)

            // Upper inactive track
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(cx, topY),
                end = Offset(cx, bottomY),
                strokeWidth = trackW,
                cap = StrokeCap.Round
            )
            // Lower vibrant green active bar
            drawLine(
                color = MaxGreen,
                start = Offset(cx, bottomY),
                end = Offset(cx, thumbY),
                strokeWidth = trackW,
                cap = StrokeCap.Round
            )
            // Crisp white circular thumb
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(cx, thumbY)
            )
        }
    }
}

@Composable
private fun HorizontalEqSlider(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    down.consume()
                    val w = size.width.coerceAtLeast(1).toFloat()
                    latestOnChange((down.position.x / w).coerceIn(0f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        latestOnChange((change.position.x / w).coerceIn(0f, 1f))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val thumbR = 7.dp.toPx()
            val trackH = 3.dp.toPx()
            val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val thumbX = thumbR + usableW * value.coerceIn(0f, 1f)

            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = Offset(thumbR, cy),
                end = Offset(size.width - thumbR, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            drawLine(
                color = MaxGreen,
                start = Offset(thumbR, cy),
                end = Offset(thumbX, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
        }
    }
}
