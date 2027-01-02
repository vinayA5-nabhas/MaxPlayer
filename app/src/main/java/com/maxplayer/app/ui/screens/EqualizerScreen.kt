package com.maxplayer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxplayer.app.data.AppSettings
import com.maxplayer.app.data.EqPresetCatalog
import com.maxplayer.app.ui.components.*
import com.maxplayer.app.ui.theme.MaxGreen
import kotlin.math.roundToInt

/**
 * Modern, minimalist Equalizer used in Main Settings (full-screen, theme-aware)
 * and inside the Video Player (rounded monochrome side drawer in landscape,
 * clean full-screen panel in portrait).
 */
@Composable
fun EqualizerPanel(
    settings: AppSettings,
    isSidePanel: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val cs = MaterialTheme.colorScheme
    val bands = remember(settings.eqBandLevelsMb) {
        List(5) { idx -> settings.eqBandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1200, 1200) }
    }

    // Derive simple 3-knob tone values (-12..+12 dB) directly from the 5 hardware bands
    val bassDb = (bands[0] / 100f).roundToInt().coerceIn(-12, 12)
    val midDb = (bands[2] / 100f).roundToInt().coerceIn(-12, 12)
    val trebleDb = (bands[4] / 100f).roundToInt().coerceIn(-12, 12)

    fun updateTone(newBassDb: Int = bassDb, newMidDb: Int = midDb, newTrebleDb: Int = trebleDb) {
        val b0 = (newBassDb * 100).coerceIn(-1200, 1200)
        val b2 = (newMidDb * 100).coerceIn(-1200, 1200)
        val b4 = (newTrebleDb * 100).coerceIn(-1200, 1200)
        val b1 = ((b0 * 0.6f + b2 * 0.4f).roundToInt()).coerceIn(-1200, 1200)
        val b3 = ((b2 * 0.4f + b4 * 0.6f).roundToInt()).coerceIn(-1200, 1200)
        onUpdateSettings(
            settings.copy(
                eqEnabled = true,
                eqPresetName = "Custom",
                eqBandLevelsMb = listOf(b0, b1, b2, b3, b4)
            )
        )
    }

    fun resetSound() {
        onUpdateSettings(
            settings.copy(
                eqPresetName = "Flat",
                eqBandLevelsMb = listOf(0, 0, 0, 0, 0),
                eqBassBoost = 0,
                eqVirtualizer = 0,
                eqReverbPreset = 0
            )
        )
    }

    val isModified = settings.eqPresetName != "Flat" ||
        bands.any { it != 0 } ||
        settings.eqBassBoost > 0 ||
        settings.eqVirtualizer > 0 ||
        settings.eqReverbPreset != 0

    val contentColumn: @Composable ColumnScope.() -> Unit = {
        // Unified Clean Header: <- Equalizer   [Reset]  [Modern Switch]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = cs.onSurface
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp)
            ) {
                Text(
                    text = "Equalizer",
                    color = cs.onSurface,
                    fontSize = if (isSidePanel) 17.sp else 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = if (settings.eqEnabled) settings.eqPresetName else "Off",
                    color = if (settings.eqEnabled) MaxGreen else cs.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }

            if (isModified) {
                IconButton(
                    onClick = { resetSound() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset equalizer",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            Switch(
                checked = settings.eqEnabled,
                onCheckedChange = { enabled ->
                    onUpdateSettings(settings.copy(eqEnabled = enabled))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = MaxGreen,
                    uncheckedThumbColor = cs.onSurfaceVariant,
                    uncheckedTrackColor = cs.surfaceVariant,
                    uncheckedBorderColor = cs.outline
                )
            )
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = cs.outlineVariant.copy(alpha = 0.65f)
        )

        // Scrollable Body (unified monochrome grouped cards)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .alpha(if (settings.eqEnabled) 1f else 0.45f)
                .padding(bottom = 24.dp)
        ) {
            // 1. Sound Profile — Clean 2x3 Grid (no bloated 12-item scroll strip)
            MaxSectionLabel("Sound Profile")

            val profiles = remember {
                EqPresetCatalog.builtInPresets.map { it.name to it.bandsMb } + listOf("Custom" to null)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (name, presetBands) ->
                                val selected = settings.eqPresetName == name
                                Surface(
                                    onClick = {
                                        if (!settings.eqEnabled) return@Surface
                                        if (presetBands != null) {
                                            onUpdateSettings(
                                                settings.copy(
                                                    eqPresetName = name,
                                                    eqBandLevelsMb = presetBands
                                                )
                                            )
                                        } else {
                                            onUpdateSettings(settings.copy(eqPresetName = "Custom"))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaxGreen.copy(alpha = 0.15f) else cs.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaxGreen else cs.outlineVariant.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = name,
                                            color = if (selected) MaxGreen else cs.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Tone — Live minimalist curve + 3 intuitive sliders (Bass, Mid, Treble)
            MaxSectionLabel("Tone")

            MaxSettingGroup {
                // Live Minimalist Curve Visualizer
                EqCurvePreview(
                    bandsMb = bands,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isSidePanel) 64.dp else 82.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )

                MaxGroupDivider()

                ToneSliderRow(
                    label = "Bass",
                    dbValue = bassDb,
                    enabled = settings.eqEnabled,
                    onDbChange = { updateTone(newBassDb = it) }
                )

                MaxGroupDivider()

                ToneSliderRow(
                    label = "Mid",
                    dbValue = midDb,
                    enabled = settings.eqEnabled,
                    onDbChange = { updateTone(newMidDb = it) }
                )

                MaxGroupDivider()

                ToneSliderRow(
                    label = "Treble",
                    dbValue = trebleDb,
                    enabled = settings.eqEnabled,
                    onDbChange = { updateTone(newTrebleDb = it) }
                )
            }

            // 3. Enhancements — Just 2 clean controls: Bass Boost pills & Surround switch
            MaxSectionLabel("Enhancements")

            MaxSettingGroup {
                // Bass Boost 4-level segmented selector (Off / Low / Med / High)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bass Boost",
                            color = cs.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        val boostTag = when {
                            settings.eqBassBoost <= 0 -> "Off"
                            settings.eqBassBoost <= 450 -> "Low"
                            settings.eqBassBoost <= 750 -> "Med"
                            else -> "High"
                        }
                        Text(
                            text = boostTag,
                            color = if (settings.eqBassBoost > 0) MaxGreen else cs.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    val levels = listOf(
                        "Off" to 0,
                        "Low" to 350,
                        "Med" to 700,
                        "High" to 1000
                    )
                    val activeLevelIndex = when {
                        settings.eqBassBoost <= 0 -> 0
                        settings.eqBassBoost <= 450 -> 1
                        settings.eqBassBoost <= 750 -> 2
                        else -> 3
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        levels.forEachIndexed { idx, (label, strength) ->
                            val selected = activeLevelIndex == idx
                            Surface(
                                onClick = {
                                    if (!settings.eqEnabled) return@Surface
                                    onUpdateSettings(settings.copy(eqBassBoost = strength))
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaxGreen.copy(alpha = 0.16f) else cs.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaxGreen else cs.outlineVariant.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) MaxGreen else cs.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                MaxGroupDivider()

                // Simple Surround Sound Toggle (replaces confusing Virtualizer & Reverb clutter)
                MaxSwitchRow(
                    title = "Surround Sound",
                    subtitle = "Wider stereo soundstage for headphones & speakers",
                    icon = Icons.Default.SurroundSound,
                    checked = settings.eqVirtualizer > 0,
                    onCheckedChange = { on ->
                        if (!settings.eqEnabled) return@MaxSwitchRow
                        onUpdateSettings(
                            settings.copy(
                                eqVirtualizer = if (on) 650 else 0,
                                eqReverbPreset = 0
                            )
                        )
                    }
                )
            }
        }
    }

    if (isSidePanel) {
        // Right-side rounded monochrome drawer over landscape video (tap video on left to close)
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onClose)
            )
            Surface(
                color = cs.surfaceContainerHigh.copy(alpha = 0.96f),
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                border = BorderStroke(1.dp, cs.outlineVariant),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(min = 300.dp, max = 380.dp)
                    .fillMaxWidth(0.46f)
                    .pointerInput(Unit) {
                        // Consume all residual touch/drag events so player volume/seek gestures never trigger
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)),
                    content = contentColumn
                )
            }
        }
    } else {
        // Full-screen Equalizer page (Main Settings or Portrait Video Player) — fully theme-aware
        Surface(
            color = cs.background,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                content = contentColumn
            )
        }
    }
}

@Composable
private fun EqCurvePreview(
    bandsMb: List<Int>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas
        val midY = h / 2f

        // Center 0dB baseline
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        val points = bandsMb.mapIndexed { idx, mb ->
            val x = (idx.toFloat() / (bandsMb.size - 1).coerceAtLeast(1)) * w
            val norm = (mb.coerceIn(-1200, 1200) / 1200f)
            val y = midY - norm * (h * 0.42f)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(MaxGreen.copy(alpha = 0.28f), MaxGreen.copy(alpha = 0.0f)),
                startY = 0f,
                endY = h
            )
        )

        drawPath(
            path = linePath,
            color = MaxGreen,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Subtle node dots at Bass, Mid, Treble points
        listOf(0, 2, 4).forEach { i ->
            val pt = points[i]
            drawCircle(color = MaxGreen, radius = 3.5.dp.toPx(), center = pt)
        }
    }
}

@Composable
private fun ToneSliderRow(
    label: String,
    dbValue: Int,
    enabled: Boolean,
    onDbChange: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnDbChange by rememberUpdatedState(onDbChange)
    val fraction = ((dbValue + 12) / 24f).coerceIn(0f, 1f)
    val dbLabel = when {
        dbValue > 0 -> "+${dbValue} dB"
        else -> "$dbValue dB"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = cs.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(54.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled) return@awaitEachGesture
                        down.consume()
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val startDb = (((down.position.x / w).coerceIn(0f, 1f) * 24f) - 12f).roundToInt().coerceIn(-12, 12)
                        latestOnDbChange(startDb)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val db = (((change.position.x / w).coerceIn(0f, 1f) * 24f) - 12f).roundToInt().coerceIn(-12, 12)
                            latestOnDbChange(db)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val trackBg = cs.surfaceVariant
            val zeroTickColor = cs.outline
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val trackH = 5.dp.toPx()
                val cursorW = 3.5.dp.toPx()
                val cursorH = 16.dp.toPx()
                val padX = cursorW / 2f + 2.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val centerX = padX + usableW * 0.5f
                val thumbX = padX + usableW * fraction

                // Full capsule track
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(padX, cy - trackH / 2f),
                    size = Size(usableW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )

                // Center 0 dB tick
                drawCircle(
                    color = zeroTickColor,
                    radius = 2.dp.toPx(),
                    center = Offset(centerX, cy)
                )

                // Active emerald segment from 0 dB center to thumb
                val segLeft = minOf(centerX, thumbX)
                val segW = (maxOf(centerX, thumbX) - segLeft).coerceAtLeast(0f)
                if (segW > 1f) {
                    drawRoundRect(
                        color = MaxGreen,
                        topLeft = Offset(segLeft, cy - trackH / 2f),
                        size = Size(segW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                }

                // Precision vertical pill cursor (matches video seekbar design language)
                drawRoundRect(
                    color = if (dbValue != 0) MaxGreen else cs.onSurface,
                    topLeft = Offset(thumbX - cursorW / 2f, cy - cursorH / 2f),
                    size = Size(cursorW, cursorH),
                    cornerRadius = CornerRadius(cursorW / 2f, cursorW / 2f)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = dbLabel,
            color = if (dbValue != 0) MaxGreen else cs.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(46.dp)
        )
    }
}
