/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.launch

/**
 * Log screen (old logWindow + btnShareLog): monospace log lines on a
 * scrollable column, save + share buttons pinned at top, back button at the
 * edge.
 *
 * Headers (=== lines) render bold in onSurface; body lines in onSurfaceVariant.
 * The fade is a bottom brush overlay (old BottomFadeView).
 */
@Composable
fun LogScreen(
    lines: List<LogLine>,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberTransformingLazyColumnState()
    // Swipe right-to-left opens the translucent fullscreen secondary menu
    // (copy / save / share) per the UI spec.
    var menuOpen by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val minSwipePx = with(LocalDensity.current) { MIN_SWIPE_DP.dp.toPx() }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(EdgeButtonSize),
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(android.R.string.cancel),
                    Modifier.size(EdgeIconSize),
                )
            }
        },
    ) { contentPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                // A leftward swipe (finger moves right -> left) opens the menu.
                .pointerInput(Unit) {
                    var dragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onDragEnd = {
                            if (dragX < -minSwipePx) menuOpen = true
                        },
                    ) { change, _ ->
                        dragX += change.positionChange().x
                        change.consume()
                    }
                },
        ) {
            val halfScreen = (LocalConfiguration.current.screenHeightDp / 2).dp
            val scope = rememberCoroutineScope()
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Top half-screen spacer with a circular scroll-to-bottom
                // button centered in it (user request).
                item(key = "top-spacer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(halfScreen),
                        contentAlignment = Alignment.Center,
                    ) {
                        FilledIconButton(
                            onClick = { scope.launch { listState.scrollToItem(lines.size - 1) } },
                            modifier = Modifier.size(ScrollButtonSize),
                        ) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = stringResource(R.string.scroll_to_bottom),
                                Modifier.size(InnerIconSize),
                            )
                        }
                    }
                }
                items(lines.size) { index ->
                    val line = lines[index]
                    Text(
                        text = line.text,
                        color = if (line.header) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (line.header) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.bodyExtraSmall
                        },
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (line.header) 2 else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                // Bottom half-screen spacer with a circular scroll-to-top
                // button centered in it (user request).
                item(key = "bottom-spacer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(halfScreen),
                        contentAlignment = Alignment.Center,
                    ) {
                        FilledIconButton(
                            onClick = { scope.launch { listState.scrollToItem(0) } },
                            modifier = Modifier.size(ScrollButtonSize),
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = stringResource(R.string.scroll_to_top),
                                Modifier.size(InnerIconSize),
                            )
                        }
                    }
                }
            }
            // Bottom fade (old BottomFadeView).
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 0.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to MaterialTheme.colorScheme.background,
                        )
                    ),
            ) {}
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
            ) {
                IconButton(
                    onClick = onSave,
                    modifier = Modifier.size(IconSize),
                ) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = stringResource(R.string.save_log),
                        Modifier.size(InnerIconSize),
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(IconSize),
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = stringResource(R.string.share_log),
                        Modifier.size(InnerIconSize),
                    )
                }
            }
            if (menuOpen) {
                // Translucent fullscreen secondary menu: copy / save / share
                // stacked top to bottom; tapping the scrim dismisses it.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            // any tap on the scrim closes the menu
                            awaitEachGesture {
                                awaitFirstDown()
                                waitForUpOrCancellation()
                                menuOpen = false
                            }
                        }
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val raw = lines.joinToString("\n") { it.text }
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(raw))
                                menuOpen = false
                            },
                            modifier = Modifier.fillMaxWidth(LogMenuWidthFraction),
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                            Text(stringResource(R.string.copy_log))
                        }
                        Button(
                            onClick = {
                                onSave()
                                menuOpen = false
                            },
                            modifier = Modifier.fillMaxWidth(LogMenuWidthFraction),
                        ) {
                            Icon(
                                Icons.Filled.Save,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                            Text(stringResource(R.string.save_log))
                        }
                        Button(
                            onClick = {
                                onShare()
                                menuOpen = false
                            },
                            modifier = Modifier.fillMaxWidth(LogMenuWidthFraction),
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                            Text(stringResource(R.string.share_log))
                        }
                    }
                }
            }
        }
    }
}

/** One log line, pre-styled by MainActivity (header flag from === markers). */
data class LogLine(
    val text: String,
    val header: Boolean,
)

private val EdgeButtonSize = 40.dp
private val EdgeIconSize = 20.dp
private val IconSize = 36.dp
private val InnerIconSize = 20.dp
private val ScrollButtonSize = 48.dp
// A leftward drag longer than this (in px) counts as an open-menu swipe.
private const val MIN_SWIPE_DP = 96
private val LogMenuWidthFraction = 0.82f
