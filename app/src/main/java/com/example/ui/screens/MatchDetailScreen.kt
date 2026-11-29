package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.LineupPlayer
import com.example.data.LiveGameDetails
import com.example.data.Match
import com.example.data.MatchEventItem
import com.example.data.MatchStatItem
import com.example.data.MatchStatus
import com.example.ui.components.SkeletonBlock
import com.example.ui.components.TeamCrest
import com.example.ui.player.ExoPlayerVideoPlayer
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.MatchDetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    detailState: MatchDetailUiState,
    onSelectServer: (Int) -> Unit,
    onRefreshStream: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val match = detailState.match ?: return
    val game = detailState.gameDetails
    val context = LocalContext.current
    val activity = context as? Activity

    var isFullscreen by remember { mutableStateOf(false) }
    var selectedCenterTab by remember { mutableIntStateOf(0) }

    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val activeServer = detailState.servers.getOrNull(detailState.selectedServerIndex)

    Scaffold(
        contentWindowInsets = if (isFullscreen) WindowInsets(0, 0, 0, 0) else TopAppBarDefaults.windowInsets,
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    title = {
                        Text(
                            text = game?.competitionName?.ifBlank { match.league } ?: match.league,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("match_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefreshStream,
                            modifier = Modifier.testTag("match_refresh_action")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        },
        modifier = modifier
    ) { innerPadding ->
        // Keep ExoPlayerVideoPlayer in a single persistent composition node across inline <-> fullscreen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isFullscreen) PaddingValues(0.dp) else innerPadding)
        ) {
            ExoPlayerVideoPlayer(
                server = activeServer,
                isResolving = detailState.isResolvingStream,
                errorMessage = detailState.streamError,
                isFullscreen = isFullscreen,
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onRetry = onRefreshStream
            )

            if (!isFullscreen) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    if (detailState.servers.isNotEmpty()) {
                        item(key = "servers") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(detailState.servers) { index, srv ->
                                    val selected = index == detailState.selectedServerIndex
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectServer(index) },
                                        shape = MaterialTheme.shapes.small,
                                        border = null,
                                        label = {
                                            Text(
                                                text = srv.name,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("server_tab_$index")
                                    )
                                }
                            }
                        }
                    }

                    item(key = "scoreboard") {
                        LiveScoreboardCard(match = match, game = game)
                    }

                    item(key = "center_tabs") {
                        val tabs = listOf(
                            "الأحداث" to Icons.Default.Timeline,
                            "الإحصائيات" to Icons.Default.BarChart,
                            "التشكيلة" to Icons.Default.Groups
                        )
                        SecondaryTabRow(
                            selectedTabIndex = selectedCenterTab,
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            tabs.forEachIndexed { idx, (label, icon) ->
                                Tab(
                                    selected = selectedCenterTab == idx,
                                    onClick = { selectedCenterTab = idx },
                                    text = { Text(label, fontWeight = FontWeight.Bold) },
                                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("match_center_tab_$idx")
                                )
                            }
                        }
                    }

                    if (detailState.isLoadingDetails && game == null) {
                        item(key = "details_skeleton") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                repeat(4) {
                                    SkeletonBlock(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        when (selectedCenterTab) {
                            0 -> {
                                val events = game?.events.orEmpty()
                                if (events.isEmpty()) {
                                    item(key = "empty_events") { EmptyMatchCenterInfo("لا توجد أحداث") }
                                } else {
                                    item(key = "events_group") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                        ) {
                                            Column {
                                                events.forEachIndexed { index, ev ->
                                                    MatchEventRow(
                                                        event = ev,
                                                        homeName = match.homeTeam,
                                                        awayName = match.awayTeam
                                                    )
                                                    if (index < events.lastIndex) {
                                                        HorizontalDivider(
                                                            thickness = 0.5.dp,
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                                            modifier = Modifier.padding(horizontal = 16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> {
                                val stats = game?.stats.orEmpty()
                                if (stats.isEmpty()) {
                                    item(key = "empty_stats") { EmptyMatchCenterInfo("لا توجد إحصائيات") }
                                } else {
                                    item(key = "stats_group") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                        ) {
                                            Column {
                                                stats.forEachIndexed { index, stat ->
                                                    MatchStatRow(stat = stat)
                                                    if (index < stats.lastIndex) {
                                                        HorizontalDivider(
                                                            thickness = 0.5.dp,
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                                            modifier = Modifier.padding(horizontal = 16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            2 -> {
                                if (game == null || (game.homeLineup.isEmpty() && game.awayLineup.isEmpty())) {
                                    item(key = "empty_lineups") { EmptyMatchCenterInfo("التشكيلة غير متاحة") }
                                } else {
                                    item(key = "lineups_section") {
                                        LineupsComparisonSection(game = game)
                                    }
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
private fun LiveScoreboardCard(match: Match, game: LiveGameDetails?) {
    val homeScore = game?.homeScore?.toString() ?: match.homeScore
    val awayScore = game?.awayScore?.toString() ?: match.awayScore
    val timeOrStatus = game?.gameTimeDisplay?.ifBlank { game.statusText } ?: match.statusLabel
    val isLive = match.status == MatchStatus.LIVE

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Home team on RIGHT (leading in RTL)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeamCrest(
                        url = match.homeLogo,
                        contentDescription = match.homeTeam,
                        size = 48.dp
                    )
                    Text(
                        text = game?.homeName?.ifBlank { match.homeTeam } ?: match.homeTeam,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                // Native RTL score row: homeScore on RIGHT (facing homeTeam), awayScore on LEFT (facing awayTeam)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.width(104.dp)
                ) {
                    if (homeScore != null && awayScore != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = homeScore,
                                style = TabularNumberStyle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp,
                                color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "-",
                                style = TabularNumberStyle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = awayScore,
                                style = TabularNumberStyle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp,
                                color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Text(
                            text = match.localTimeDisplay,
                            style = TabularNumberStyle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }

                    if (isLive || match.status == MatchStatus.FINISHED || match.status == MatchStatus.COMING_SOON) {
                        Surface(
                            color = if (isLive) LivePulseRed else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = timeOrStatus,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isLive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Away team on LEFT (trailing in RTL)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeamCrest(
                        url = match.awayLogo,
                        contentDescription = match.awayTeam,
                        size = 48.dp
                    )
                    Text(
                        text = game?.awayName?.ifBlank { match.awayTeam } ?: match.awayTeam,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!game?.venueName.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stadium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = game!!.venueName!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchEventRow(event: MatchEventItem, homeName: String, awayName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                text = event.minuteDisplay.ifBlank { "-" },
                style = TabularNumberStyle,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        EventTypeBadge(typeName = event.typeName)

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = event.playerName.ifBlank { event.typeName },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = buildString {
                    append(event.typeName)
                    if (!event.subTypeName.isNullOrBlank()) append(" (${event.subTypeName})")
                    append(" · ")
                    append(if (event.isHomeTeam) homeName else awayName)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EventTypeBadge(typeName: String) {
    when {
        typeName.contains("صفراء") -> Box(
            modifier = Modifier
                .size(width = 12.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFEAB308))
        )
        typeName.contains("حمراء") -> Box(
            modifier = Modifier
                .size(width = 12.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(LivePulseRed)
        )
        typeName.contains("تبديل") -> Icon(
            imageVector = Icons.Default.SwapHoriz,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        typeName.contains("هدف") -> Icon(
            imageVector = Icons.Default.SportsSoccer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        else -> Icon(
            imageVector = Icons.Default.Circle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(10.dp)
        )
    }
}

@Composable
private fun MatchStatRow(stat: MatchStatItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stat.homeValue,
                style = TabularNumberStyle,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stat.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stat.awayValue,
                style = TabularNumberStyle,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LinearProgressIndicator(
            progress = { stat.homeFraction },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun LineupsComparisonSection(game: LiveGameDetails) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TeamLineupCard(
            teamName = game.homeName,
            formation = game.homeFormation,
            players = game.homeLineup,
            isHome = true
        )
        TeamLineupCard(
            teamName = game.awayName,
            formation = game.awayFormation,
            players = game.awayLineup,
            isHome = false
        )
    }
}

@Composable
private fun TeamLineupCard(
    teamName: String,
    formation: String?,
    players: List<LineupPlayer>,
    isHome: Boolean
) {
    val starters = players.filter { it.isStarter }
    val subs = players.filter { !it.isStarter }
    val headerAccent = if (isHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = teamName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = headerAccent
                )
                if (!formation.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = formation,
                            style = TabularNumberStyle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = headerAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (starters.isNotEmpty()) {
                Text(
                    text = "التشكيلة الأساسية",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                starters.forEach { p ->
                    LineupPlayerRow(player = p, highlight = isHome)
                }
            }
            if (subs.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Text(
                    text = "البدلاء",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                subs.forEach { p ->
                    LineupPlayerRow(player = p, highlight = false)
                }
            }
        }
    }
}

@Composable
private fun LineupPlayerRow(player: LineupPlayer, highlight: Boolean) {
    val badgeBg = if (highlight) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeText = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = badgeBg,
            shape = CircleShape,
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = player.jerseyNumber?.toString() ?: "-",
                    style = TabularNumberStyle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = badgeText
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (player.position.isNotBlank()) {
                Text(
                    text = player.position,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!player.rating.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = player.rating,
                    style = TabularNumberStyle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyMatchCenterInfo(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.SportsSoccer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
