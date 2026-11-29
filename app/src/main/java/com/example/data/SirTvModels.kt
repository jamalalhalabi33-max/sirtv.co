package com.example.data

import androidx.compose.runtime.Immutable

enum class MatchDayTab(val titleAr: String, val path: String) {
    YESTERDAY("الأمس", "yesterday-matches/"),
    TODAY("اليوم", ""),
    TOMORROW("الغد", "tomorrow-matches/")
}

enum class MatchStatus {
    LIVE,
    COMING_SOON,
    NOT_STARTED,
    FINISHED
}

@Immutable
data class GoalScorer(
    val playerName: String,
    val minute: String,
    val displayText: String = if (minute.isBlank()) playerName else "$playerName $minute"
)

@Immutable
data class Match(
    val id: String,
    val externalMatchId: String?,
    val homeTeam: String,
    val homeLogo: String,
    val awayTeam: String,
    val awayLogo: String,
    val homeScore: String?,
    val awayScore: String?,
    val status: MatchStatus,
    val statusLabel: String,
    val startIso: String,
    val localTimeDisplay: String,
    val homeScorers: List<GoalScorer> = emptyList(),
    val awayScorers: List<GoalScorer> = emptyList(),
    val channel: String,
    val commentator: String,
    val league: String,
    val watchUrl: String,
    val metaLine: String = listOf(channel, commentator).filter { it.isNotBlank() }.joinToString(" · ")
)

@Immutable
data class StreamServer(
    val name: String,
    val streamUrl: String,
    val fallbackUrls: List<String>,
    val referer: String,
    val origin: String,
    val isHls: Boolean = true
)

@Immutable
data class StreamResolutionResult(
    val servers: List<StreamServer>,
    val externalMatchId: String?,
    val kooraApiBase: String,
    val errorMessage: String? = null
)

@Immutable
data class StandingLeague(
    val id: String,
    val name: String,
    val shortName: String,
    val logoUrl: String
)

@Immutable
data class StandingRow(
    val position: Int,
    val teamName: String,
    val teamLogo: String,
    val leagueName: String,
    val played: Int,
    val winsDrawsLosses: String,
    val goalDiff: String,
    val points: Int,
    val zoneColorHex: String?,
    val groupName: String? = null,
    val zoneColorArgb: Int? = null
)

@Immutable
data class NewsArticle(
    val id: Int,
    val title: String,
    val excerpt: String,
    val contentHtml: String,
    val imageUrl: String,
    val dateDisplay: String,
    val link: String,
    val categoryName: String,
    val metaLine: String = listOf(categoryName, dateDisplay).filter { it.isNotBlank() }.joinToString(" · ")
)

@Immutable
data class SiteSectionLink(
    val slug: String,
    val title: String,
    val url: String
)

@Immutable
data class PageSection(
    val heading: String,
    val paragraphs: List<String>
)

@Immutable
data class ParsedSitePage(
    val title: String,
    val sections: List<PageSection>,
    val url: String
)

@Immutable
data class LineupPlayer(
    val id: Long,
    val name: String,
    val jerseyNumber: Int?,
    val position: String,
    val rating: String?,
    val isStarter: Boolean
)

@Immutable
data class MatchEventItem(
    val minuteDisplay: String,
    val typeName: String,
    val subTypeName: String?,
    val playerName: String,
    val isHomeTeam: Boolean
)

@Immutable
data class MatchStatItem(
    val name: String,
    val homeValue: String,
    val awayValue: String,
    val homeFraction: Float
)

@Immutable
data class LiveGameDetails(
    val competitionName: String,
    val venueName: String?,
    val statusText: String,
    val gameTimeDisplay: String,
    val homeName: String,
    val awayName: String,
    val homeScore: Int?,
    val awayScore: Int?,
    val homeFormation: String?,
    val awayFormation: String?,
    val homeLineup: List<LineupPlayer>,
    val awayLineup: List<LineupPlayer>,
    val events: List<MatchEventItem>,
    val stats: List<MatchStatItem>
)
