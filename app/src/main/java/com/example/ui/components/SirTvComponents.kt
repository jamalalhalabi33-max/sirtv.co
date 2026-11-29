package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision

@Composable
fun TeamCrest(
    url: String,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    context: Context = LocalContext.current,
    sizePx: Int = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) },
    plateColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
) {
    Box(
        modifier = modifier
            .size(size)
            .drawBehind { drawCircle(color = plateColor) },
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank()) {
            val request = remember(url, sizePx) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(sizePx)
                    .precision(Precision.INEXACT)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                contentScale = ContentScale.Fit
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.SportsSoccer,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
    )
}

@Composable
fun MatchesSkeletonList(modifier: Modifier = Modifier) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        repeat(3) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBlock(
                    modifier = Modifier
                        .width(140.dp)
                        .height(16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceColor, cardShape)
                ) {
                    repeat(2) { rowIdx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SkeletonBlock(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape
                                )
                                SkeletonBlock(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(14.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.width(88.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SkeletonBlock(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(22.dp)
                                )
                                SkeletonBlock(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .height(16.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SkeletonBlock(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape
                                )
                                SkeletonBlock(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(14.dp)
                                )
                            }
                        }
                        if (rowIdx == 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StandingsSkeletonList(modifier: Modifier = Modifier) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBlock(
            modifier = Modifier
                .width(160.dp)
                .height(20.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(surfaceColor, RoundedCornerShape(12.dp))
        ) {
            repeat(10) { idx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkeletonBlock(modifier = Modifier.size(20.dp))
                    SkeletonBlock(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape
                    )
                    SkeletonBlock(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                    )
                    SkeletonBlock(
                        modifier = Modifier
                            .width(28.dp)
                            .height(14.dp)
                    )
                    SkeletonBlock(
                        modifier = Modifier
                            .width(28.dp)
                            .height(14.dp)
                    )
                }
                if (idx < 9) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = dividerColor,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NewsSkeletonList(modifier: Modifier = Modifier) {
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(surfaceColor)
        ) {
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                shape = RoundedCornerShape(0.dp)
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SkeletonBlock(
                    modifier = Modifier
                        .width(88.dp)
                        .height(14.dp)
                )
                SkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                )
            }
        }

        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(surfaceColor, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBlock(
                    modifier = Modifier.size(84.dp),
                    shape = RoundedCornerShape(8.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(
                        modifier = Modifier
                            .width(90.dp)
                            .height(12.dp)
                    )
                    SkeletonBlock(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                    )
                    SkeletonBlock(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SitePageSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SkeletonBlock(
            modifier = Modifier
                .width(180.dp)
                .height(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        repeat(6) { idx ->
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth(if (idx % 3 == 2) 0.72f else 1f)
                    .height(15.dp)
            )
        }
    }
}
