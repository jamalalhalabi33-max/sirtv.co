package com.example.data

import androidx.core.text.HtmlCompat
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object SirTvHtmlParser {

    // Pre-compiled regular expressions (avoid allocation inside list parsing loops)
    private val REGEX_HTML_TAGS = Regex("<[^>]+>")
    private val REGEX_WHITESPACE = Regex("\\s+")
    private val REGEX_MATCH_HEADER = Regex("""<div class="AY_Match([^"]*)"([^>]*)>""")
    private val REGEX_ATTR_ID = Regex("""id="([^"]+)"""")
    private val REGEX_ATTR_START = Regex("""data-start="([^"]+)"""")
    private val REGEX_TM1_BLOCK = Regex("""<div class=['"]MT_Team TM1['"]>(.*?)<div class=["']MT_Data["']>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_TM2_BLOCK = Regex("""<div class=['"]MT_Team TM2['"]>(.*?)<div class=["']MT_Info["']|<div class=['"]MT_Team TM2['"]>(.*?)<a\s+href=""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_IMG_SRC = Regex("""<img[^>]+src=["']([^"']+)["']""")
    private val REGEX_TM_NAME = Regex("""<div class=["']TM_Name["']>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_MT_DATA = Regex("""<div class=["']MT_Data["']>(.*?)<div class=['"]MT_Team TM2['"]>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_MT_TIME_START = Regex("""<span class=['"]MT_Time['"][^>]*data-start=["']([^"']+)["']""")
    private val REGEX_MT_TIME_TEXT = Regex("""<span class=['"]MT_Time['"][^>]*>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_RS_GOALS = Regex("""<span class=["']RS-goals["']>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_MT_STAT = Regex("""<div class=['"]MT_Stat['"]>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_HOME_SCORERS = Regex("""<div class=["']SC_Home_Group["']>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_AWAY_SCORERS = Regex("""<div class=["']SC_Away_Group["']>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_SCORER_SPLIT = Regex("""<span class=["']SC_Scorer["']>""")
    private val REGEX_SCORER_MIN = Regex("""(\d+(?:\+\d+)?')""")
    private val REGEX_MT_INFO = Regex("""<div class=["']MT_Info["']>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_LI = Regex("""<li[^>]*>(.*?)</li>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_WATCH_LINK = Regex("""<a\s+href=["']([^"']+)["']([^>]*)>\s*<div class=['"]MT_Mask['"]>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_LINK_TITLE = Regex("""title=["']([^"']+)["']""")
    private val REGEX_EXT_MATCH_PARAM = Regex("""[?&](?:m|match)=(\d+)""")
    private val REGEX_EXT_MATCH_PATH = Regex("""/(\d+)/?(?:\?.*)?$""")

    private val REGEX_STANDINGS_LEAGUE = Regex(
        """<a\s+class="siir-std__side-league[^"]*"\s+href="https://tvsiir\.co/standings/\?league=(\d+)"[^>]*>(.*?)</a>""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val REGEX_LEAGUE_FULL = Regex("""<span class="siir-std__side-name--full">(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_LEAGUE_SHORT = Regex("""<span class="siir-std__side-name--short">(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_STANDINGS_TBODY = Regex("""<table class="siir-std__table">.*?<tbody>(.*?)</tbody>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_TR = Regex("""<tr([^>]*)>(.*?)</tr>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_TD = Regex("""<td([^>]*)>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_ZONE_COLOR = Regex("""--siir-zone:([^;"\s]+)""")
    private val REGEX_STRONG = Regex("""<strong>(.*?)</strong>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_SPAN = Regex("""<span>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)

    private val REGEX_NEWS_ITEM = Regex(
        """<div class=['"]gr-item['"]>\s*<a[^>]+href=["']([^"']+)["'][^>]*>(.*?)</a>\s*</div>""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val REGEX_DATA_OR_SRC = Regex("""data-src=["']([^"']+)["']|src=["']([^"']+)["']""")
    private val REGEX_H3 = Regex("""<h3[^>]*>(.*?)</h3>""", RegexOption.DOT_MATCHES_ALL)

    private val REGEX_SCRIPT = Regex("<script.*?</script>", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_STYLE = Regex("<style.*?</style>", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_BLOCK_ELEM = Regex("""<(h[1-4]|p|li)[^>]*>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_H1 = Regex("""<h1[^>]*>(.*?)</h1>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_TITLE = Regex("""<title>(.*?)</title>""", RegexOption.DOT_MATCHES_ALL)
    private val REGEX_ARTICLE_BODY = Regex(
        """<div[^>]*class=["'][^"']*(?:EntryContent|the-post|entry-content|post-content)[^"']*["'][^>]*>(.*?)</div>\s*</article>|(<article.*?</article>)""",
        RegexOption.DOT_MATCHES_ALL
    )

    private val inputDatePatterns = arrayOf(
        "yyyy-MM-dd HH:mmXXX",
        "yyyy-MM-dd HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mmZ"
    )

    private val threadParsers = ThreadLocal.withInitial {
        inputDatePatterns.map { SimpleDateFormat(it, Locale.US) }
    }

    private val threadOutputFormat = ThreadLocal.withInitial {
        SimpleDateFormat("hh:mm a", Locale.US)
    }

    fun unescapeHtml(raw: String): String {
        if (raw.isBlank()) return ""
        if (!raw.contains('&')) {
            return raw.replace('\u00A0', ' ').trim()
        }
        val sb = StringBuilder(raw.length)
        var i = 0
        val len = raw.length
        var hasUnknownNamedEntity = false
        while (i < len) {
            val c = raw[i]
            if (c == '&') {
                val semi = raw.indexOf(';', startIndex = i + 1)
                if (semi in (i + 2)..(i + 10)) {
                    val entity = raw.substring(i + 1, semi)
                    val decoded: Char? = when {
                        entity == "amp" -> '&'
                        entity == "lt" -> '<'
                        entity == "gt" -> '>'
                        entity == "quot" -> '"'
                        entity == "apos" || entity == "#039" || entity == "#39" -> '\''
                        entity == "nbsp" -> ' '
                        entity == "ndash" -> '-'
                        entity == "mdash" -> '-'
                        entity == "laquo" -> '«'
                        entity == "raquo" -> '»'
                        entity.startsWith("#x") || entity.startsWith("#X") ->
                            entity.substring(2).toIntOrNull(16)?.toChar()
                        entity.startsWith("#") ->
                            entity.substring(1).toIntOrNull(10)?.toChar()
                        else -> {
                            hasUnknownNamedEntity = true
                            null
                        }
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(if (c == '\u00A0') ' ' else c)
            i++
        }
        val fast = sb.toString().trim()
        if (!hasUnknownNamedEntity) return fast
        return HtmlCompat.fromHtml(fast, HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
    }

    private fun stripTags(html: String): String {
        if (html.isBlank()) return ""
        return unescapeHtml(html.replace(REGEX_HTML_TAGS, " ").replace(REGEX_WHITESPACE, " "))
    }

    fun parseMatches(html: String): List<Match> {
        val result = ArrayList<Match>()
        val marker = "<div class=\"AY_Match"
        val parts = html.split(marker)
        if (parts.size <= 1) return result

        for (i in 1 until parts.size) {
            val block = marker + parts[i].substringBefore("<div class=\"AYa")
            val match = parseSingleMatchCard(block, i)
            if (match != null) {
                result.add(match)
            }
        }
        return result
    }

    private fun parseSingleMatchCard(block: String, index: Int): Match? {
        val headerTag = REGEX_MATCH_HEADER.find(block) ?: return null
        val classStr = headerTag.groupValues[1].lowercase(Locale.ROOT)
        val attrsStr = headerTag.groupValues[2]

        val matchId = REGEX_ATTR_ID.find(attrsStr)?.groupValues?.get(1) ?: "m-$index"
        val dataStart = REGEX_ATTR_START.find(attrsStr)?.groupValues?.get(1) ?: ""

        val status = when {
            "live" in classStr || "started" in classStr -> MatchStatus.LIVE
            "comming-soon" in classStr -> MatchStatus.COMING_SOON
            "finished" in classStr -> MatchStatus.FINISHED
            else -> MatchStatus.NOT_STARTED
        }

        val tm1Block = REGEX_TM1_BLOCK.find(block)?.groupValues?.get(1) ?: ""
        val homeLogo = REGEX_IMG_SRC.find(tm1Block)?.groupValues?.get(1) ?: ""
        val homeName = stripTags(REGEX_TM_NAME.find(tm1Block)?.groupValues?.get(1) ?: "")

        val tm2Block = REGEX_TM2_BLOCK.find(block)?.value ?: ""
        val awayLogo = REGEX_IMG_SRC.find(tm2Block)?.groupValues?.get(1) ?: ""
        val awayName = stripTags(REGEX_TM_NAME.find(tm2Block)?.groupValues?.get(1) ?: "")

        if (homeName.isBlank() || awayName.isBlank()) return null

        val mtDataBlock = REGEX_MT_DATA.find(block)?.groupValues?.get(1) ?: ""

        val timeAttr = REGEX_MT_TIME_START.find(mtDataBlock)?.groupValues?.get(1) ?: dataStart
        val rawTimeText = stripTags(REGEX_MT_TIME_TEXT.find(mtDataBlock)?.groupValues?.get(1) ?: "")

        val goals = REGEX_RS_GOALS.findAll(mtDataBlock)
            .map { stripTags(it.groupValues[1]) }
            .toList()
        val homeScore = goals.getOrNull(0)?.takeIf { it.isNotBlank() && it != "-" }
        val awayScore = goals.getOrNull(1)?.takeIf { it.isNotBlank() && it != "-" }

        val rawStat = stripTags(REGEX_MT_STAT.find(mtDataBlock)?.groupValues?.get(1) ?: "")
        val localTime = formatLocalTime(timeAttr.ifBlank { rawTimeText }, rawTimeText)

        val statusLabel = when {
            rawStat.isNotBlank() -> rawStat
            status == MatchStatus.LIVE -> "مباشر"
            status == MatchStatus.COMING_SOON -> "قريباً"
            status == MatchStatus.FINISHED -> "انتهت"
            else -> localTime
        }

        val homeScorersBlock = REGEX_HOME_SCORERS.find(mtDataBlock)?.groupValues?.get(1) ?: ""
        val awayScorersBlock = REGEX_AWAY_SCORERS.find(mtDataBlock)?.groupValues?.get(1) ?: ""

        val homeScorers = parseScorers(homeScorersBlock)
        val awayScorers = parseScorers(awayScorersBlock)

        val mtInfoBlock = REGEX_MT_INFO.find(block)?.groupValues?.get(1) ?: ""
        val infoItems = REGEX_LI.findAll(mtInfoBlock)
            .map { stripTags(it.groupValues[1]) }
            .toList()

        val rawChannel = normalizeMetaValue(infoItems.getOrNull(0))
        val rawCommentator = normalizeMetaValue(infoItems.getOrNull(1))
        var rawLeague = normalizeMetaValue(infoItems.getOrNull(2))

        val linkMatch = REGEX_WATCH_LINK.find(block)
        val watchUrl = linkMatch?.groupValues?.get(1)?.trim() ?: ""
        val linkTitle = linkMatch?.groupValues?.get(2)?.let {
            REGEX_LINK_TITLE.find(it)?.groupValues?.get(1)
        } ?: ""

        if (rawLeague.isBlank() && linkTitle.contains("في دوري ")) {
            rawLeague = linkTitle.substringAfter("في دوري ").trim()
        }

        val externalMatchId = extractExternalMatchId(watchUrl)

        return Match(
            id = matchId,
            externalMatchId = externalMatchId,
            homeTeam = homeName,
            homeLogo = homeLogo,
            awayTeam = awayName,
            awayLogo = awayLogo,
            homeScore = homeScore,
            awayScore = awayScore,
            status = status,
            statusLabel = statusLabel,
            startIso = timeAttr,
            localTimeDisplay = localTime,
            homeScorers = homeScorers,
            awayScorers = awayScorers,
            channel = rawChannel,
            commentator = rawCommentator,
            league = rawLeague.ifBlank { "مباريات متنوعة" },
            watchUrl = watchUrl
        )
    }

    private fun normalizeMetaValue(value: String?): String {
        val v = value?.trim() ?: return ""
        return if (v == "غير معروف" || v == "غير محدد" || v == "-") "" else v
    }

    private fun parseScorers(block: String): List<GoalScorer> {
        if (block.isBlank()) return emptyList()
        return block.split(REGEX_SCORER_SPLIT)
            .drop(1)
            .mapNotNull { chunk ->
                val raw = chunk.substringBefore("</div>")
                val full = stripTags(raw)
                val min = REGEX_SCORER_MIN.find(full)?.groupValues?.get(1) ?: ""
                val player = full.replace(min, "").trim()
                if (player.isNotBlank()) GoalScorer(player, min) else null
            }
    }

    fun extractExternalMatchId(url: String): String? {
        if (url.isBlank()) return null
        REGEX_EXT_MATCH_PARAM.find(url)?.let { return it.groupValues[1] }
        REGEX_EXT_MATCH_PATH.find(url)?.let { return it.groupValues[1] }
        return null
    }

    private fun formatLocalTime(isoStart: String, fallback: String): String {
        val cleaned = isoStart.trim()
        val parsers = threadParsers.get() ?: emptyList()
        val out = threadOutputFormat.get()
        for (parser in parsers) {
            try {
                val date = parser.parse(cleaned)
                if (date != null && out != null) {
                    out.timeZone = TimeZone.getDefault()
                    return out.format(date)
                        .replace("AM", "ص")
                        .replace("PM", "م")
                }
            } catch (_: Exception) {
            }
        }
        return fallback.ifBlank { "--:--" }
    }

    fun parseStandings(html: String): Pair<List<StandingLeague>, List<StandingRow>> {
        val leagues = ArrayList<StandingLeague>()
        for (m in REGEX_STANDINGS_LEAGUE.findAll(html)) {
            val id = m.groupValues[1]
            val inner = m.groupValues[2]
            val fullName = stripTags(REGEX_LEAGUE_FULL.find(inner)?.groupValues?.get(1) ?: "")
            val shortName = stripTags(REGEX_LEAGUE_SHORT.find(inner)?.groupValues?.get(1) ?: fullName)
            val logo = REGEX_IMG_SRC.find(inner)?.groupValues?.get(1) ?: ""
            if (fullName.isNotBlank() && leagues.none { it.id == id }) {
                leagues.add(StandingLeague(id = id, name = fullName, shortName = shortName, logoUrl = logo))
            }
        }

        val rows = ArrayList<StandingRow>()
        val tbody = REGEX_STANDINGS_TBODY.find(html)?.groupValues?.get(1) ?: return leagues to rows

        var currentGroup: String? = null
        for (tr in REGEX_TR.findAll(tbody)) {
            val trAttrs = tr.groupValues[1]
            val trBody = tr.groupValues[2]

            if ("siir-std__group" in trAttrs) {
                currentGroup = stripTags(trBody)
                continue
            }

            val tds = REGEX_TD.findAll(trBody).toList()
            if (tds.size < 6) continue

            val posAttrs = tds[0].groupValues[1]
            val pos = stripTags(tds[0].groupValues[2]).toIntOrNull() ?: continue
            val zoneColor = REGEX_ZONE_COLOR.find(posAttrs)?.groupValues?.get(1)

            val teamCell = tds[1].groupValues[2]
            val teamLogo = REGEX_IMG_SRC.find(teamCell)?.groupValues?.get(1) ?: ""
            val teamName = stripTags(REGEX_STRONG.find(teamCell)?.groupValues?.get(1) ?: "")
            val leagueName = stripTags(REGEX_SPAN.find(teamCell)?.groupValues?.get(1) ?: "")

            val played = stripTags(tds[2].groupValues[2]).toIntOrNull() ?: 0
            val wdl = stripTags(tds[3].groupValues[2])
            val gd = stripTags(tds[4].groupValues[2])
            val pts = stripTags(tds[5].groupValues[2]).toIntOrNull() ?: 0

            if (teamName.isNotBlank()) {
                val parsedColor = if (!zoneColor.isNullOrBlank()) {
                    try {
                        android.graphics.Color.parseColor(zoneColor.trim())
                    } catch (_: Exception) {
                        null
                    }
                } else null

                rows.add(
                    StandingRow(
                        position = pos,
                        teamName = teamName,
                        teamLogo = teamLogo,
                        leagueName = leagueName,
                        played = played,
                        winsDrawsLosses = wdl,
                        goalDiff = gd,
                        points = pts,
                        zoneColorHex = zoneColor,
                        groupName = currentGroup,
                        zoneColorArgb = parsedColor
                    )
                )
            }
        }

        return leagues to rows
    }

    fun parseWpNewsJson(jsonText: String): List<NewsArticle> {
        val arr = JSONArray(jsonText)
        val articles = ArrayList<NewsArticle>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optInt("id", i)
            val title = unescapeHtml(obj.optJSONObject("title")?.optString("rendered") ?: "")
            val excerpt = stripTags(obj.optJSONObject("excerpt")?.optString("rendered") ?: "")
            val contentHtml = obj.optJSONObject("content")?.optString("rendered") ?: ""
            val link = obj.optString("link", "")
            val dateStr = obj.optString("date", "").take(10)

            var imageUrl = ""
            var categoryName = "أخبار الرياضة"
            val embedded = obj.optJSONObject("_embedded")
            if (embedded != null) {
                val mediaArr = embedded.optJSONArray("wp:featuredmedia")
                if (mediaArr != null && mediaArr.length() > 0) {
                    imageUrl = mediaArr.getJSONObject(0).optString("source_url", "")
                }
                val termGroups = embedded.optJSONArray("wp:term")
                if (termGroups != null && termGroups.length() > 0) {
                    val cats = termGroups.optJSONArray(0)
                    if (cats != null && cats.length() > 0) {
                        categoryName = unescapeHtml(cats.getJSONObject(0).optString("name", categoryName))
                    }
                }
            }

            if (title.isNotBlank()) {
                articles.add(
                    NewsArticle(
                        id = id,
                        title = title,
                        excerpt = excerpt,
                        contentHtml = contentHtml,
                        imageUrl = imageUrl,
                        dateDisplay = dateStr,
                        link = link,
                        categoryName = categoryName
                    )
                )
            }
        }
        return articles
    }

    fun parseNewsHtmlFallback(html: String): List<NewsArticle> {
        val articles = ArrayList<NewsArticle>()
        var idx = 1
        for (m in REGEX_NEWS_ITEM.findAll(html)) {
            val link = m.groupValues[1]
            val inner = m.groupValues[2]
            val img = REGEX_DATA_OR_SRC.find(inner)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: ""
            val title = stripTags(REGEX_H3.find(inner)?.groupValues?.get(1) ?: "")
            if (title.isNotBlank()) {
                articles.add(
                    NewsArticle(
                        id = idx++,
                        title = title,
                        excerpt = "",
                        contentHtml = "",
                        imageUrl = img,
                        dateDisplay = "اليوم",
                        link = link,
                        categoryName = "أخبار الرياضة"
                    )
                )
            }
        }
        return articles
    }

    fun parseHtmlArticleParagraphs(html: String): List<PageSection> {
        val cleaned = html
            .replace(REGEX_SCRIPT, "")
            .replace(REGEX_STYLE, "")

        val sections = ArrayList<PageSection>()
        var currentHeading = ""
        val currentParagraphs = ArrayList<String>()

        for (m in REGEX_BLOCK_ELEM.findAll(cleaned)) {
            val tag = m.groupValues[1].lowercase(Locale.ROOT)
            val text = stripTags(m.groupValues[2])
            if (text.isBlank()) continue
            if (tag.startsWith("h")) {
                if (currentHeading.isNotBlank() || currentParagraphs.isNotEmpty()) {
                    sections.add(PageSection(currentHeading, currentParagraphs.toList()))
                    currentParagraphs.clear()
                }
                currentHeading = text
            } else {
                currentParagraphs.add(text)
            }
        }
        if (currentHeading.isNotBlank() || currentParagraphs.isNotEmpty()) {
            sections.add(PageSection(currentHeading, currentParagraphs.toList()))
        }
        return sections
    }

    fun parseSitePageContent(html: String, url: String): ParsedSitePage {
        val title = stripTags(
            REGEX_H1.find(html)?.groupValues?.get(1)
                ?: REGEX_TITLE.find(html)?.groupValues?.get(1)
                ?: "سير تيفي"
        ).substringBefore("|").trim()

        val articleBody = REGEX_ARTICLE_BODY.find(html)
            ?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }
            ?: html.substringAfter("<main", html)

        val sections = parseHtmlArticleParagraphs(articleBody)
            .filter { section ->
                section.paragraphs.any { it.length > 20 } || section.heading.isNotBlank()
            }
        return ParsedSitePage(title = title, sections = sections, url = url)
    }
}
