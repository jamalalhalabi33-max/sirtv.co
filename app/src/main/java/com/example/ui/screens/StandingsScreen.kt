package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.StandingLeague
import com.example.data.StandingRow
import com.example.ui.components.StandingsSkeletonList
import com.example.ui.components.TeamCrest
import com.example.ui.theme.TabularNumberStyle

private val TableHeaderShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val TableBottomShape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
private val LeaguePillShape = RoundedCornerShape(8.dp)
private val ZoneIndicatorShape = RoundedCornerShape(2.dp)

@Immutable
private sealed interface StandingListItem {
    val key: String
    val contentType: String

    @Immutable
    data class GroupHeader(
        val groupName: String,
        override val key: String,
        override val contentType: String = "standing_group"
    ) : StandingListItem

    @Immutable
    data class TeamRow(
        val row: StandingRow,
        val isLast: Boolean,
        override val key: String,
        override val contentType: String = "standing_row"
    ) : StandingListItem
}

@Composable
fun StandingsScreen(
    leagues: List<StandingLeague>,
    selectedLeagueId: String?,
    rows: List<StandingRow>,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectLeague: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val logoPx = remember(density) { with(density) { 22.dp.roundToPx() } }
    val crestPx = remember(density) { with(density) { 26.dp.roundToPx() } }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val surfaceElevatedColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val plateColor = surfaceVariantColor.copy(alpha = 0.55f)
    val listState = rememberLazyListState()

    val tableItems = remember(rows) {
        val result = ArrayList<StandingListItem>(rows.size + 4)
        var lastGroup: String? = null
        val lastIdx = rows.lastIndex
        rows.forEachIndexed { idx, row ->
            if (!row.groupName.isNullOrBlank() && row.groupName != lastGroup) {
                lastGroup = row.groupName
                result.add(
                    StandingListItem.GroupHeader(
                        groupName = row.groupName,
                        key = "group_${row.groupName}_$idx"
                    )
                )
            }
            result.add(
                StandingListItem.TeamRow(
                    row = row,
                    isLast = idx == lastIdx,
                    key = "row_${row.teamName}_${row.position}_$idx"
                )
            )
        }
        result
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (leagues.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = leagues,
                    key = { it.id },
                    contentType = { "standing_league" }
                ) { league ->
                    val isSelected = league.id == selectedLeagueId
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .background(
                                color = if (isSelected) primaryColor else surfaceColor,
                                shape = LeaguePillShape
                            )
                            .clip(LeaguePillShape)
                            .clickable { onSelectLeague(league.id) }
                            .padding(horizontal = 14.dp)
                            .testTag("standings_league_${league.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (league.logoUrl.isNotBlank()) {
                            val req = remember(league.logoUrl, logoPx) {
                                ImageRequest.Builder(context)
                                    .data(league.logoUrl)
                                    .size(logoPx)
                                    .precision(Precision.INEXACT)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = league.name,
                                modifier = Modifier.size(22.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Text(
                            text = league.shortName.ifBlank { league.name },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) onPrimaryColor else onSurfaceColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when {
            isLoading && rows.isEmpty() -> {
                StandingsSkeletonList()
            }

            errorMessage != null && rows.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = onSurfaceVariantColor,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurfaceVariantColor,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            shape = LeaguePillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> {
                val activeLeagueName = leagues.find { it.id == selectedLeagueId }?.name
                    ?: rows.firstOrNull()?.leagueName
                    ?: "جدول الترتيب"

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeLeagueName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isLoading) {
                            Spacer(Modifier.width(12.dp))
                            CircularProgressIndicator(
                                color = primaryColor,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surfaceVariantColor, TableHeaderShape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#",
                            modifier = Modifier.width(32.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurfaceVariantColor
                        )
                        Text(
                            text = "الفريق",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurfaceVariantColor
                        )
                        Text(
                            text = "لعب",
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurfaceVariantColor
                        )
                        Text(
                            text = "فارق",
                            modifier = Modifier.width(42.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurfaceVariantColor
                        )
                        Text(
                            text = "نقاط",
                            modifier = Modifier.width(42.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurfaceVariantColor
                        )
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("standings_table")
                    ) {
                        items(
                            items = tableItems,
                            key = { it.key },
                            contentType = { it.contentType }
                        ) { item ->
                            when (item) {
                                is StandingListItem.GroupHeader -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(surfaceElevatedColor)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = item.groupName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryColor
                                        )
                                    }
                                }

                                is StandingListItem.TeamRow -> {
                                    StandingTableRow(
                                        row = item.row,
                                        isLast = item.isLast,
                                        context = context,
                                        crestPx = crestPx,
                                        surfaceColor = surfaceColor,
                                        primaryColor = primaryColor,
                                        onSurfaceColor = onSurfaceColor,
                                        onSurfaceVariantColor = onSurfaceVariantColor,
                                        dividerColor = dividerColor,
                                        plateColor = plateColor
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
private fun StandingTableRow(
    row: StandingRow,
    isLast: Boolean,
    context: Context,
    crestPx: Int,
    surfaceColor: Color,
    primaryColor: Color,
    onSurfaceColor: Color,
    onSurfaceVariantColor: Color,
    dividerColor: Color,
    plateColor: Color
) {
    val zoneColor = row.zoneColorArgb?.let { Color(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = surfaceColor,
                shape = if (isLast) TableBottomShape else RectangleShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.width(32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (zoneColor != null) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(18.dp)
                            .background(zoneColor, ZoneIndicatorShape)
                    )
                }
                Text(
                    text = "${row.position}",
                    style = TabularNumberStyle,
                    fontWeight = FontWeight.Bold,
                    color = zoneColor ?: onSurfaceColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TeamCrest(
                    url = row.teamLogo,
                    contentDescription = row.teamName,
                    size = 26.dp,
                    context = context,
                    sizePx = crestPx,
                    plateColor = plateColor
                )
                Text(
                    text = row.teamName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = onSurfaceColor
                )
            }

            Text(
                text = "${row.played}",
                modifier = Modifier.width(36.dp),
                textAlign = TextAlign.Center,
                style = TabularNumberStyle,
                color = onSurfaceVariantColor,
                maxLines = 1,
                softWrap = false
            )

            Text(
                text = row.goalDiff.ifBlank { "0" },
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.Center,
                style = TabularNumberStyle,
                color = onSurfaceVariantColor,
                maxLines = 1,
                softWrap = false
            )

            Text(
                text = "${row.points}",
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.Center,
                style = TabularNumberStyle,
                fontWeight = FontWeight.ExtraBold,
                color = primaryColor,
                maxLines = 1,
                softWrap = false
            )
        }

        if (!isLast) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerColor,
                modifier = Modifier.padding(start = 48.dp)
            )
        }
    }
}
