/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.launch

/**
 * Log screen (old logWindow + btnShareLog): monospace log lines on a
 * scrollable column, save + share buttons pinned at top. The top spacer
 * carries the scroll-to-bottom button and the menu button that opens
 * [LogMenuScreen]; the bottom spacer carries scroll-to-top.
 *
 * Headers (=== lines) render bold in onSurface; body lines in onSurfaceVariant.
 * The fade is a bottom brush overlay (old BottomFadeView).
 */
@Composable
fun LogScreen(
    lines: List<LogLine>,
    onOpenMenu: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(
        scrollState = listState,
    ) { contentPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val halfScreen = (LocalConfiguration.current.screenHeightDp / 2).dp
            val scope = rememberCoroutineScope()
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Top half-screen spacer with the circular scroll-to-bottom
                // button and the circular menu button beside it, both centered
                // (user request).
                item(key = "top-spacer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(halfScreen),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            FilledIconButton(
                                onClick = onOpenMenu,
                                modifier = Modifier.size(ScrollButtonSize),
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.log_menu),
                                    Modifier.size(InnerIconSize),
                                )
                            }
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
        }
    }
}

/** One log line, pre-styled by MainActivity (header flag from === markers). */
data class LogLine(
    val text: String,
    val header: Boolean,
)

private val IconSize = 36.dp
private val InnerIconSize = 20.dp
private val ScrollButtonSize = 48.dp
