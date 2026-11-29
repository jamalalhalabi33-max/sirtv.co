package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Match
import com.example.data.MatchDayTab
import com.example.data.MatchStatus
import com.example.ui.components.MatchesSkeletonList
import com.example.ui.components.TeamCrest
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.TabularNumberStyle

private val CardSingleShape = RoundedCornerShape(12.dp)
private val CardTopShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
private val CardBottomShape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
private val BadgePillShape = RoundedCornerShape(8.dp)

@Immutable
private sealed interface MatchListRow {
    val key: String
    val contentType: String

    @Immutable
    data class LeagueHeader(
        val leagueName: String,
        val countText: String,
        val isFirstHeader: Boolean,
        override val key: String,
        override val contentType: String = "league_header"
    ) : MatchListRow

    @Immutable
    data class MatchCardRow(
        val match: Match,
        val isFirstInGroup: Boolean,
        val isLastInGroup: Boolean,
        override val key: String,
        override val contentType: String = "match_row"
    ) : MatchListRow
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeMatchesScreen(
    selectedDayTab: MatchDayTab,
    matches: List<Match>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    selectedLeagueFilter: String,
    searchQuery: String,
    isSearchActive: Boolean,
    onSelectDayTab: (MatchDayTab) -> Unit,
    onSelectLeagueFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (Match) -> Unit,
    modifier: Modifier = Modifier
) {
    val liveCount = remember(matches) { matches.count { it.status == MatchStatus.LIVE } }

    val availableLeagues = remember(matches, liveCount) {
        val leagues = matches.map { it.league }
            .filter { it.isNotBlank() && it != "مباريات متنوعة" }
            .distinct()
        buildList {
            add("الكل")
            if (liveCount > 0) add("مباشر")
            addAll(leagues)
        }
    }

    val flatListRows = remember(matches, selectedLeagueFilter, searchQuery) {
        val filtered = matches.filter { match ->
            val filterOk = when (selectedLeagueFilter) {
                "الكل" -> true
                "مباشر" -> match.status == MatchStatus.LIVE
                else -> match.league == selectedLeagueFilter
            }
            val queryOk = if (searchQuery.isBlank()) true else {
                match.homeTeam.contains(searchQuery, ignoreCase = true) ||
                    match.awayTeam.contains(searchQuery, ignoreCase = true) ||
                    match.league.contains(searchQuery, ignoreCase = true) ||
                    match.channel.contains(searchQuery, ignoreCase = true)
            }
            filterOk && queryOk
        }

        val grouped = filtered.groupBy { it.league }
        val result = ArrayList<MatchListRow>(filtered.size + grouped.size)
        var groupIndex = 0
        grouped.forEach { (leagueName, leagueMatches) ->
            result.add(
                MatchListRow.LeagueHeader(
                    leagueName = leagueName,
                    countText = "${leagueMatches.size}",
                    isFirstHeader = groupIndex == 0,
                    key = "hdr_$leagueName"
                )
            )
            val lastIdx = leagueMatches.lastIndex
            leagueMatches.forEachIndexed { idx, match ->
                result.add(
                    MatchListRow.MatchCardRow(
                        match = match,
                        isFirstInGroup = idx == 0,
                        isLastInGroup = idx == lastIdx,
                        key = "m_${match.id}"
                    )
                )
            }
            groupIndex++
        }
        result
    }

    // Hoist CompositionLocal and theme reads ONCE above LazyColumn
    val context = LocalContext.current
    val density = LocalDensity.current
    val crestSizePx = remember(density) { with(density) { 42.dp.roundToPx() } }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onBackgroundColor = MaterialTheme.colorScheme.onBackground
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val plateColor = surfaceVariantColor.copy(alpha = 0.55f)
    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DayTabBar(
                selectedTab = selectedDayTab,
                onSelectTab = onSelectDayTab,
                surfaceColor = surfaceColor,
                surfaceVariantColor = surfaceVariantColor,
                onSurfaceColor = onSurfaceColor,
                onSurfaceVariantColor = onSurfaceVariantColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onToggleSearch(!isSearchActive) },
                modifier = Modifier
                    .size(48.dp)
                    .clip(BadgePillShape)
                    .background(if (isSearchActive) primaryColor else surfaceVariantColor)
                    .testTag("toggle_search_button")
            ) {
                Icon(
                    imageVector = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = if (isSearchActive) "إغلاق" else "بحث",
                    tint = if (isSearchActive) onPrimaryColor else onSurfaceColor
                )
            }
        }

        AnimatedVisibility(visible = isSearchActive) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث عن فريق أو بطولة...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
                    .testTag("matches_search_input")
            )
        }

        if (availableLeagues.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                items(
                    items = availableLeagues,
                    key = { it },
                    contentType = { "league_chip" }
                ) { filter ->
                    val selected = selectedLeagueFilter == filter
                    val isLiveChip = filter == "مباشر"
                    val chipBg = when {
                        selected && isLiveChip -> LivePulseRed
                        selected -> primaryColor
                        else -> surfaceVariantColor.copy(alpha = 0.7f)
                    }
                    val chipText = when {
                        selected && isLiveChip -> Color.White
                        selected -> onPrimaryColor
                        else -> onSurfaceColor
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(48.dp)
                            .padding(vertical = 4.dp)
                            .background(chipBg, BadgePillShape)
                            .clip(BadgePillShape)
                            .clickable { onSelectLeagueFilter(filter) }
                            .padding(horizontal = 14.dp)
                            .testTag("filter_chip_$filter")
                    ) {
                        Text(
                            text = if (isLiveChip) "مباشر ($liveCount)" else filter,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = chipText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                isLoading && matches.isEmpty() -> {
                    MatchesSkeletonList()
                }

                errorMessage != null && matches.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsSoccer,
                                contentDescription = null,
                                tint = onSurfaceVariantColor,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRefresh,
                                shape = BadgePillShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                modifier = Modifier.testTag("matches_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                flatListRows.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsSoccer,
                                contentDescription = null,
                                tint = onSurfaceVariantColor,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = "لا توجد مباريات",
                                style = MaterialTheme.typography.titleMedium,
                                color = onSurfaceVariantColor
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("matches_list")
                    ) {
                        items(
                            items = flatListRows,
                            key = { it.key },
                            contentType = { it.contentType }
                        ) { row ->
                            when (row) {
                                is MatchListRow.LeagueHeader -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 4.dp,
                                                end = 4.dp,
                                                top = if (row.isFirstHeader) 4.dp else 24.dp,
                                                bottom = 10.dp
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.leagueName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = onBackgroundColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = row.countText,
                                            style = TabularNumberStyle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = onSurfaceVariantColor
                                        )
                                    }
                                }

                                is MatchListRow.MatchCardRow -> {
                                    val shape: Shape = when {
                                        row.isFirstInGroup && row.isLastInGroup -> CardSingleShape
                                        row.isFirstInGroup -> CardTopShape
                                        row.isLastInGroup -> CardBottomShape
                                        else -> RectangleShape
                                    }
                                    MatchRow(
                                        match = row.match,
                                        shape = shape,
                                        showBottomDivider = !row.isLastInGroup,
                                        context = context,
                                        crestSizePx = crestSizePx,
                                        surfaceColor = surfaceColor,
                                        surfaceVariantColor = surfaceVariantColor,
                                        primaryColor = primaryColor,
                                        onPrimaryColor = onPrimaryColor,
                                        onSurfaceColor = onSurfaceColor,
                                        onSurfaceVariantColor = onSurfaceVariantColor,
                                        dividerColor = dividerColor,
                                        plateColor = plateColor,
                                        onClick = { onMatchClick(row.match) }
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
private fun DayTabBar(
    selectedTab: MatchDayTab,
    onSelectTab: (MatchDayTab) -> Unit,
    surfaceColor: Color,
    surfaceVariantColor: Color,
    onSurfaceColor: Color,
    onSurfaceVariantColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .background(surfaceVariantColor, CardSingleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MatchDayTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(
                        color = if (isSelected) surfaceColor else Color.Transparent,
                        shape = BadgePillShape
                    )
                    .clip(BadgePillShape)
                    .clickable { onSelectTab(tab) }
                    .testTag("day_tab_${tab.name}")
            ) {
                Text(
                    text = tab.titleAr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) onSurfaceColor else onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MatchRow(
    match: Match,
    shape: Shape = CardSingleShape,
    showBottomDivider: Boolean = false,
    context: Context = LocalContext.current,
    crestSizePx: Int = with(LocalDensity.current) { 42.dp.roundToPx() },
    surfaceColor: Color = MaterialTheme.colorScheme.surface,
    surfaceVariantColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    onPrimaryColor: Color = MaterialTheme.colorScheme.onPrimary,
    onSurfaceColor: Color = MaterialTheme.colorScheme.onSurface,
    onSurfaceVariantColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    dividerColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    plateColor: Color = surfaceVariantColor.copy(alpha = 0.55f),
    onClick: () -> Unit
) {
    val isLive = match.status == MatchStatus.LIVE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor, shape)
            .clickable(onClick = onClick)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 18.dp,
                bottom = if (showBottomDivider) 0.dp else 18.dp
            )
            .testTag("match_card_${match.id}"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Home Team on RIGHT (RTL start)
            TeamBadgeColumn(
                name = match.homeTeam,
                logoUrl = match.homeLogo,
                context = context,
                crestSizePx = crestSizePx,
                plateColor = plateColor,
                textColor = onSurfaceColor,
                modifier = Modifier.weight(1f)
            )

            // Center Score / Kickoff Time (native RTL so homeScore stays on RIGHT facing homeTeam)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.width(96.dp)
            ) {
                if (match.status == MatchStatus.NOT_STARTED || match.status == MatchStatus.COMING_SOON) {
                    Text(
                        text = match.localTimeDisplay,
                        style = TabularNumberStyle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = onSurfaceColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (match.status == MatchStatus.COMING_SOON) {
                        Box(
                            modifier = Modifier
                                .background(primaryColor, BadgePillShape)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "قريباً",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = onPrimaryColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = match.homeScore ?: "0",
                            style = TabularNumberStyle,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            color = if (isLive) primaryColor else onSurfaceColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "-",
                            style = TabularNumberStyle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = onSurfaceVariantColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = match.awayScore ?: "0",
                            style = TabularNumberStyle,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            color = if (isLive) primaryColor else onSurfaceColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        modifier = Modifier
                            .background(
                                if (isLive) LivePulseRed else surfaceVariantColor,
                                BadgePillShape
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLive) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = match.statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isLive) Color.White else onSurfaceVariantColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Away Team on LEFT (RTL end)
            TeamBadgeColumn(
                name = match.awayTeam,
                logoUrl = match.awayLogo,
                context = context,
                crestSizePx = crestSizePx,
                plateColor = plateColor,
                textColor = onSurfaceColor,
                modifier = Modifier.weight(1f)
            )
        }

        if (match.homeScorers.isNotEmpty() || match.awayScorers.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start
                ) {
                    match.homeScorers.forEach { s ->
                        Text(
                            text = s.displayText,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    match.awayScorers.forEach { s ->
                        Text(
                            text = s.displayText,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (match.metaLine.isNotBlank()) {
            Text(
                text = match.metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariantColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showBottomDivider) {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerColor
            )
        }
    }
}

@Composable
private fun TeamBadgeColumn(
    name: String,
    logoUrl: String,
    context: Context,
    crestSizePx: Int,
    plateColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TeamCrest(
            url = logoUrl,
            contentDescription = name,
            size = 42.dp,
            context = context,
            sizePx = crestSizePx,
            plateColor = plateColor
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
