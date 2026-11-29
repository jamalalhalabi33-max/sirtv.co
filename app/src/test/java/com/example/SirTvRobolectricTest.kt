package com.example

import com.example.data.MatchDayTab
import com.example.data.SirTvHtmlParser
import com.example.data.SirTvNetworkClient
import com.example.data.SirTvRepository
import com.example.data.StreamResolver
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SirTvRobolectricTest {

    @Test
    fun `fetch and parse real matches from tvsiir`() = runBlocking {
        val today = SirTvRepository.fetchMatches(MatchDayTab.TODAY)
        assertTrue("Expected real matches from tvsiir.co", today.isNotEmpty())
        val first = today.first()
        assertTrue(first.homeTeam.isNotBlank())
        assertTrue(first.awayTeam.isNotBlank())
        assertTrue(first.watchUrl.isNotBlank())
    }

    @Test
    fun `fetch and parse real standings and news`() = runBlocking {
        val (leagues, rows) = SirTvRepository.fetchStandings(null)
        assertTrue("Expected standing leagues", leagues.isNotEmpty())
        assertTrue("Expected standing rows", rows.isNotEmpty())

        val news = SirTvRepository.fetchNews()
        assertTrue("Expected real news articles", news.isNotEmpty())
        assertTrue(news.first().title.isNotBlank())
    }

    @Test
    fun `resolve live stream and verify m3u8 manifest`() = runBlocking {
        val matches = SirTvRepository.fetchMatches(MatchDayTab.TODAY)
        val target = matches.firstOrNull { it.watchUrl.contains("m=") } ?: matches.first()
        val result = StreamResolver.resolveMatchStreams(target.watchUrl, target.externalMatchId)
        assertTrue("Expected at least 1 resolved stream server, error=${result.errorMessage}", result.servers.isNotEmpty())

        val server = result.servers.first()
        assertFalse(server.streamUrl.isBlank())

        // Verify at least one candidate returns valid #EXTM3U playlist
        val candidates = listOf(server.streamUrl) + server.fallbackUrls
        var gotM3u8 = false
        for (url in candidates) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", SirTvNetworkClient.DEFAULT_USER_AGENT)
                    .header("Referer", server.referer)
                    .header("Origin", server.origin)
                    .build()
                SirTvNetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: ""
                        if (body.contains("#EXTM3U")) {
                            gotM3u8 = true
                        }
                    }
                }
                if (gotM3u8) break
            } catch (_: Exception) {
            }
        }
        assertTrue("Expected live #EXTM3U manifest from resolved stream", gotM3u8)

        val extId = result.externalMatchId
        assertNotNull(extId)
        val details = SirTvRepository.fetchLiveGameDetails(result.kooraApiBase, extId!!)
        assertNotNull("Expected live game details from koora-l.live", details)
    }

    @Test
    fun `parse html scorers handles multiple goals cleanly`() {
        val sample = """
            <div class="AY_Match live" id="m-100" data-start="2026-11-29 18:30+01:00">
                <div class='MT_Team TM1'><div class="TM_Logo"><img src="https://example.com/a.webp"/></div><div class="TM_Name">فريق أ</div></div>
                <div class="MT_Data">
                    <span class='MT_Time' data-start="2026-11-29 18:30+01:00">18:30</span>
                    <span class="MT_Result"><span class="RS-goals">2</span><span>-</span><span class="RS-goals">1</span></span>
                    <div class='MT_Stat'>75'</div>
                    <div class="MT_Scorers"><div class="SC_Home_Group"><span class="SC_Scorer">لاعب أول <span dir="ltr">12'</span></span><span class="SC_Scorer">لاعب ثاني <span dir="ltr">55'</span></span></div><div class="SC_Away_Group"><span class="SC_Scorer">مهاجم <span dir="ltr">30'</span></span></div></div>
                </div>
                <div class='MT_Team TM2'><div class="TM_Logo"><img src="https://example.com/b.webp"/></div><div class="TM_Name">فريق ب</div></div>
                <div class="MT_Info"><ul><li><span>beIN 1</span></li><li><span>عصام الشوالي</span></li><li><span>الدوري الإسباني</span></li></ul></div>
                <a href="https://siiiir.hes-goals.mov/?m=12345&p=87350"><div class='MT_Mask'></div></a>
            </div>
        """.trimIndent()

        val parsed = SirTvHtmlParser.parseMatches(sample)
        assertTrue(parsed.size == 1)
        assertTrue(parsed[0].homeTeam == "فريق أ")
        assertTrue(parsed[0].awayTeam == "فريق ب")
        assertTrue(parsed[0].homeScore == "2")
        assertTrue(parsed[0].awayScore == "1")
        assertTrue(parsed[0].homeScorers.size == 2)
        assertTrue(parsed[0].awayScorers.size == 1)
        assertTrue(parsed[0].externalMatchId == "12345")
    }
}
