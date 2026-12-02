/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text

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
                .background(MaterialTheme.colorScheme.background),
        ) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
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

private val EdgeButtonSize = 40.dp
private val EdgeIconSize = 20.dp
private val IconSize = 36.dp
private val InnerIconSize = 20.dp
