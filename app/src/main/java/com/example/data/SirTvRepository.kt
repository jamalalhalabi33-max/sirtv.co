package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

object SirTvRepository {

    val siteSections = listOf(
        SiteSectionLink("live-hd", "بث مباشر HD", "https://tvsiir.co/live-hd/"),
        SiteSectionLink("kora-online", "كورة اون لاين", "https://tvsiir.co/kora-online/"),
        SiteSectionLink("hes-goals", "Hes Goals", "https://tvsiir.co/hes-goals/"),
        SiteSectionLink("leagues", "البطولات والدوريات", "https://tvsiir.co/leagues/"),
        SiteSectionLink("about", "من نحن", "https://tvsiir.co/about/"),
        SiteSectionLink("privacy", "سياسة الخصوصية", "https://tvsiir.co/privacy/"),
        SiteSectionLink("contact", "اتصل بنا", "https://tvsiir.co/contact/")
    )

    suspend fun fetchMatches(dayTab: MatchDayTab): List<Match> = withContext(Dispatchers.IO) {
        val url = SirTvNetworkClient.BASE_URL + dayTab.path
        val html = SirTvNetworkClient.fetchText(url)
        SirTvHtmlParser.parseMatches(html)
    }

    suspend fun fetchStandings(leagueId: String? = null): Pair<List<StandingLeague>, List<StandingRow>> =
        withContext(Dispatchers.IO) {
            val url = if (leagueId.isNullOrBlank()) {
                "${SirTvNetworkClient.BASE_URL}standings/"
            } else {
                "${SirTvNetworkClient.BASE_URL}standings/?league=$leagueId"
            }
            val html = SirTvNetworkClient.fetchText(url)
            SirTvHtmlParser.parseStandings(html)
        }

    suspend fun fetchNews(): List<NewsArticle> = withContext(Dispatchers.IO) {
        try {
            val json = SirTvNetworkClient.fetchText(
                "${SirTvNetworkClient.BASE_URL}wp-json/wp/v2/posts?per_page=15&_embed"
            )
            val parsed = SirTvHtmlParser.parseWpNewsJson(json)
            if (parsed.isNotEmpty()) parsed else fetchNewsFromHtml()
        } catch (_: Exception) {
            fetchNewsFromHtml()
        }
    }

    private suspend fun fetchNewsFromHtml(): List<NewsArticle> {
        val html = SirTvNetworkClient.fetchText(SirTvNetworkClient.BASE_URL)
        return SirTvHtmlParser.parseNewsHtmlFallback(html)
    }

    suspend fun fetchSitePage(url: String): ParsedSitePage = withContext(Dispatchers.IO) {
        val html = SirTvNetworkClient.fetchText(url)
        SirTvHtmlParser.parseSitePageContent(html, url)
    }

    suspend fun resolveStreams(watchUrl: String, externalMatchId: String?): StreamResolutionResult =
        withContext(Dispatchers.IO) {
            StreamResolver.resolveMatchStreams(watchUrl, externalMatchId)
        }

    suspend fun fetchLiveGameDetails(apiBase: String, externalMatchId: String): LiveGameDetails? =
        withContext(Dispatchers.IO) {
            try {
                val base = apiBase.trimEnd('/')
                coroutineScope {
                    val gameDeferred = async {
                        SirTvNetworkClient.fetchText("$base/game/$externalMatchId", referer = "https://n2.sirtv.info/")
                    }
                    val statsDeferred = async {
                        try {
                            SirTvNetworkClient.fetchText("$base/stats/$externalMatchId", referer = "https://n2.sirtv.info/")
                        } catch (_: Exception) {
                            ""
                        }
                    }

                    val gameRaw = gameDeferred.await()
                    val gameJson = JSONObject(gameRaw).optJSONObject("game") ?: return@coroutineScope null
                    val statsRaw = statsDeferred.await()

                    val homeObj = gameJson.optJSONObject("homeCompetitor") ?: JSONObject()
                    val awayObj = gameJson.optJSONObject("awayCompetitor") ?: JSONObject()
                    val homeId = homeObj.optLong("id", -1L)
                    val awayId = awayObj.optLong("id", -1L)

                    val homeName = homeObj.optString("name", "")
                    val awayName = awayObj.optString("name", "")
                    val homeScore = if (homeObj.has("score") && !homeObj.isNull("score")) homeObj.optDouble("score").roundToInt() else null
                    val awayScore = if (awayObj.has("score") && !awayObj.isNull("score")) awayObj.optDouble("score").roundToInt() else null

                    val memberNames = HashMap<Long, String>(48)
                    gameJson.optJSONArray("members")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val m = arr.getJSONObject(i)
                            val id = m.optLong("id", -1L)
                            val name = m.optString("name").ifBlank { m.optString("shortName") }
                            if (id > 0 && name.isNotBlank()) {
                                memberNames[id] = name
                            }
                        }
                    }

                    val homeLineupObj = homeObj.optJSONObject("lineups")
                    val awayLineupObj = awayObj.optJSONObject("lineups")

                    val homeLineup = parseLineup(homeLineupObj, memberNames)
                    val awayLineup = parseLineup(awayLineupObj, memberNames)

                    val events = mutableListOf<MatchEventItem>()
                    gameJson.optJSONArray("events")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val e = arr.getJSONObject(i)
                            val compId = e.optLong("competitorId", -1L)
                            val minute = e.optString("gameTimeDisplay", "")
                            val playerId = e.optLong("playerId", -1L)
                            val evType = e.optJSONObject("eventType")
                            val typeName = evType?.optString("name", "") ?: ""
                            val subTypeName = evType?.optString("subTypeName")?.takeIf { it.isNotBlank() }
                            val playerName = memberNames[playerId] ?: ""
                            if (typeName.isNotBlank()) {
                                events.add(
                                    MatchEventItem(
                                        minuteDisplay = minute,
                                        typeName = typeName,
                                        subTypeName = subTypeName,
                                        playerName = playerName,
                                        isHomeTeam = compId == homeId
                                    )
                                )
                            }
                        }
                    }

                    val stats = parseStats(statsRaw, homeId, awayId)

                    LiveGameDetails(
                        competitionName = gameJson.optString("competitionDisplayName", ""),
                        venueName = gameJson.optJSONObject("venue")?.optString("name")?.takeIf { it.isNotBlank() },
                        statusText = gameJson.optString("statusText", ""),
                        gameTimeDisplay = gameJson.optString("gameTimeDisplay", ""),
                        homeName = homeName,
                        awayName = awayName,
                        homeScore = homeScore,
                        awayScore = awayScore,
                        homeFormation = homeLineupObj?.optString("formation")?.takeIf { it.isNotBlank() },
                        awayFormation = awayLineupObj?.optString("formation")?.takeIf { it.isNotBlank() },
                        homeLineup = homeLineup,
                        awayLineup = awayLineup,
                        events = events.reversed(),
                        stats = stats
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun parseLineup(lineupObj: JSONObject?, memberNames: Map<Long, String>): List<LineupPlayer> {
        if (lineupObj == null) return emptyList()
        val arr = lineupObj.optJSONArray("members") ?: return emptyList()
        val list = ArrayList<LineupPlayer>(arr.length())
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val id = m.optLong("id", -1L)
            val status = m.optInt("status", 1)
            val pos = m.optJSONObject("position")?.optString("name", "") ?: ""
            val rating = if (m.has("ranking") && !m.isNull("ranking")) {
                val r = m.optDouble("ranking", 0.0)
                if (r > 0) String.format(java.util.Locale.US, "%.1f", r) else null
            } else null
            val jersey = if (m.has("jerseyNumber") && !m.isNull("jerseyNumber")) m.optInt("jerseyNumber") else null
            val name = memberNames[id] ?: "لاعب #$id"
            list.add(
                LineupPlayer(
                    id = id,
                    name = name,
                    jerseyNumber = jersey,
                    position = pos,
                    rating = rating,
                    isStarter = status == 1
                )
            )
        }
        return list
    }

    private fun parseStats(statsRaw: String, homeId: Long, awayId: Long): List<MatchStatItem> {
        if (statsRaw.isBlank()) return emptyList()
        return try {
            val arr = JSONObject(statsRaw).optJSONArray("statistics") ?: return emptyList()
            val grouped = linkedMapOf<String, Pair<String?, String?>>()
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val name = s.optString("name", "")
                val compId = s.optLong("competitorId", -1L)
                val value = s.optString("value", "")
                if (name.isBlank() || value.isBlank()) continue
                val existing = grouped[name] ?: (null to null)
                grouped[name] = if (compId == homeId) {
                    value to existing.second
                } else if (compId == awayId) {
                    existing.first to value
                } else {
                    existing
                }
            }
            grouped.mapNotNull { (name, pair) ->
                val h = pair.first ?: return@mapNotNull null
                val a = pair.second ?: return@mapNotNull null
                val hNum = h.replace("%", "").toFloatOrNull() ?: 0f
                val aNum = a.replace("%", "").toFloatOrNull() ?: 0f
                val total = hNum + aNum
                val frac = if (total > 0f) (hNum / total).coerceIn(0.05f, 0.95f) else 0.5f
                MatchStatItem(name = name, homeValue = h, awayValue = a, homeFraction = frac)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
