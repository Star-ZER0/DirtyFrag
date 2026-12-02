/*
 * Copyright (C) 2026 The DirtyFrag Contributors
 * SPDX-License-Identifier: GPL-2.0-only
 */
package cc.star0.weardirtyfrag

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/** The project's GitHub repository (opened in the browser by openUrl). */
private const val ProjectUrl = "https://github.com/Star-ZER0/DirtyFrag"

/** The author's personal homepage. */
private const val AuthorUrl = "https://star0.cc"

/**
 * About page (modeled after WearPomodoro's): the app icon and name, the
 * author block with their avatar, a link row for the author homepage and
 * the GitHub project, and a muted back button at the bottom. The links are
 * opened in the browser via [onOpenUrl]; the app itself stays offline.
 */
@Composable
fun AboutScreen(
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    AppScaffold {
        ScreenScaffold(
            scrollState = listState,
            modifier = modifier,
        ) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "header") {
                    ListHeader(
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(
                                ListHeaderDefaults.minimumTopListContentPadding,
                                ListHeaderDefaults.minimumBottomListContentPadding,
                            ),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(
                            text = stringResource(R.string.about),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                item(key = "app") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item(key = "author") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.author_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.author_name),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Image(
                            painter = painterResource(R.drawable.star_zer0),
                            contentDescription = stringResource(R.string.author_avatar_description),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape),
                        )
                    }
                }
                item(key = "author_homepage") {
                    Button(
                        onClick = { onOpenUrl(AuthorUrl) },
                        icon = {
                            Icon(
                                Icons.Filled.Home,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.author_homepage), maxLines = 1)
                    }
                }
                item(key = "github") {
                    Button(
                        onClick = { onOpenUrl(ProjectUrl) },
                        icon = {
                            Icon(
                                Icons.Filled.RocketLaunch,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.github_project), maxLines = 1)
                    }
                }
                item(key = "github_url") {
                    Text(
                        text = ProjectUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumVerticalContentPadding(
                                ListHeaderDefaults.minimumTopListContentPadding,
                                ListHeaderDefaults.minimumBottomListContentPadding,
                            ),
                        style = MaterialTheme.typography.bodyExtraSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Back at the bottom, muted rather than accent-colored.
                item(key = "back") {
                    FilledTonalButton(
                        onClick = onBack,
                        icon = {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                Modifier.size(InnerIconSize),
                            )
                        },
                        modifier = listItem(transformationSpec, minListPadding = true),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(stringResource(R.string.back), maxLines = 1)
                    }
                }
            }
        }
    }
}

