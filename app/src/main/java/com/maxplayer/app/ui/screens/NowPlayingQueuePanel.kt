package com.maxplayer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.maxplayer.app.data.MediaRepository
import com.maxplayer.app.data.PlayerQueueItem
import com.maxplayer.app.ui.components.SharedThumbnailCache
import com.maxplayer.app.ui.components.SharedThumbnailDispatcher
import com.maxplayer.app.ui.components.loadVideoThumbnailFrame
import com.maxplayer.app.ui.theme.MaxGreen
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingQueuePanel(
    items: List<PlayerQueueItem>,
    currentIndex: Int,
    isSidePanel: Boolean,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onMoveSelectedBlock: (selectedIndices: Set<Int>, moveUp: Boolean) -> Set<Int>,
    onClose: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    // Long-press multi-select state for rearranging specific videos
    var selectedForReorder by remember { mutableStateOf<Set<Int>>(emptySet()) }
    // Live drag-to-reorder state (via '=' handle)
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val latestItems by rememberUpdatedState(items)
    val latestOnMoveItem by rememberUpdatedState(onMoveItem)

    // Keep selected indices in bounds if list shrinks
    LaunchedEffect(items.size) {
        selectedForReorder = selectedForReorder.filter { it in items.indices }.toSet()
    }

    // Scroll to the currently playing video when panel opens
    LaunchedEffect(Unit) {
        if (currentIndex in items.indices && currentIndex > 2) {
            listState.scrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    BackHandler {
        if (selectedForReorder.isNotEmpty()) {
            selectedForReorder = emptySet()
        } else {
            onClose()
        }
    }

    val panelBg = Color(0xF2101413)
    val activeRowBg = Color(0xFF152C26)
    val selectedRowBg = Color(0xFF1B3A31)
    val rowSwapThresholdPx = with(density) { 62.dp.toPx() }

    val panelContent: @Composable ColumnScope.() -> Unit = {
        // Header: "Now playing" + Reorder Controls when videos are long-press selected
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedForReorder.isNotEmpty()) "${selectedForReorder.size} selected to reorder" else "Now playing",
                    color = Color.White,
                    fontSize = if (selectedForReorder.isNotEmpty()) 16.sp else 21.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selectedForReorder.isNotEmpty()) {
                    Text(
                        text = "Tap more videos or use arrows to move",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }

            if (selectedForReorder.isNotEmpty()) {
                val canMoveUp = selectedForReorder.minOrNull()?.let { it > 0 } == true
                val canMoveDown = selectedForReorder.maxOrNull()?.let { it < items.lastIndex } == true

                IconButton(
                    enabled = canMoveUp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedForReorder = onMoveSelectedBlock(selectedForReorder, true)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "Move up",
                        tint = if (canMoveUp) MaxGreen else Color.White.copy(alpha = 0.30f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    enabled = canMoveDown,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedForReorder = onMoveSelectedBlock(selectedForReorder, false)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Move down",
                        tint = if (canMoveDown) MaxGreen else Color.White.copy(alpha = 0.30f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { selectedForReorder = emptySet() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Done reordering",
                        tint = MaxGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Queue Items List
        LazyColumn(
            state = listState,
            userScrollEnabled = draggingIndex == null,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            itemsIndexed(
                items = items,
                key = { _, item -> item.queueId }
            ) { idx, item ->
                val isPlayingItem = idx == currentIndex
                val isSelected = idx in selectedForReorder
                val isDragging = draggingIndex == idx
                val latestIdx by rememberUpdatedState(idx)

                val rowBg = when {
                    isDragging -> selectedRowBg
                    isSelected -> selectedRowBg
                    isPlayingItem -> activeRowBg
                    else -> Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(rowBg)
                        .then(
                            if (isSelected || isDragging) {
                                Modifier.border(1.2.dp, MaxGreen.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                            } else Modifier
                        )
                        .combinedClickable(
                            onClick = {
                                if (selectedForReorder.isNotEmpty()) {
                                    selectedForReorder = if (idx in selectedForReorder) {
                                        selectedForReorder - idx
                                    } else {
                                        selectedForReorder + idx
                                    }
                                } else {
                                    onSelectIndex(idx)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedForReorder = if (idx in selectedForReorder) {
                                    selectedForReorder - idx
                                } else {
                                    selectedForReorder + idx
                                }
                            }
                        )
                        .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Drag Handle (=): touch & drag vertically to rearrange immediately with tactile ticks
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .pointerInput(item.queueId) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedForReorder = emptySet()
                                        draggingIndex = latestIdx
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggingIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val curDrag = draggingIndex ?: return@detectVerticalDragGestures
                                        dragOffsetY += dragAmount
                                        if (dragOffsetY > rowSwapThresholdPx && curDrag < latestItems.lastIndex) {
                                            latestOnMoveItem(curDrag, curDrag + 1)
                                            draggingIndex = curDrag + 1
                                            dragOffsetY -= rowSwapThresholdPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetY < -rowSwapThresholdPx && curDrag > 0) {
                                            latestOnMoveItem(curDrag, curDrag - 1)
                                            draggingIndex = curDrag - 1
                                            dragOffsetY += rowSwapThresholdPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = if (isPlayingItem || isSelected || isDragging) MaxGreen else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    // Real Video Thumbnail with Duration Badge
                    QueueItemThumbnail(
                        item = item,
                        modifier = Modifier
                            .width(86.dp)
                            .height(50.dp)
                    )

                    Spacer(Modifier.width(12.dp))

                    // Video Title
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = if (isPlayingItem) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.width(4.dp))

                    // Right Action: Remove (X) button or Selected check badge
                    if (selectedForReorder.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaxGreen else Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = { onRemoveIndex(idx) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove from queue",
                                tint = Color.White.copy(alpha = 0.80f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (isSidePanel) {
        // Right-side rounded dark drawer overlaying landscape video (tap video on left to close)
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onClose)
            )
            Surface(
                color = panelBg,
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(min = 300.dp, max = 420.dp)
                    .fillMaxWidth(0.46f)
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
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)),
                    content = panelContent
                )
            }
        }
    } else {
        // Bottom rounded dark sheet in portrait orientation
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onClose)
            )
            Surface(
                color = panelBg,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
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
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                    content = panelContent
                )
            }
        }
    }
}

@Composable
private fun QueueItemThumbnail(
    item: PlayerQueueItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val key = item.uri.toString()
    var bitmap by remember(key) { mutableStateOf(SharedThumbnailCache.get(key)) }

    LaunchedEffect(key, item.durationMs) {
        val cached = SharedThumbnailCache.get(key)
        if (cached != null) {
            bitmap = cached
        } else {
            val loaded = withContext(SharedThumbnailDispatcher) {
                loadVideoThumbnailFrame(context, item.uri, item.durationMs, item.filePath)
            }
            if (loaded != null) {
                SharedThumbnailCache.put(key, loaded)
                bitmap = loaded
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1E2221))
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.Center)
            )
        }

        if (item.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = MediaRepository.formatDuration(item.durationMs),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
