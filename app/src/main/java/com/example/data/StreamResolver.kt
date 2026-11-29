package com.example.data

import android.util.Base64
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.random.Random

object StreamResolver {

    private val defaultActiveDomains = listOf(
        "https://jqyjghfms1mu8zcd1.livekooravip.com/",
        "https://912ac5c8a38e08cd2.livekooravip.com/",
        "https://65ddcb63cafd3.livekooravip.com/"
    )

    private val HEX_CHARS = "0123456789abcdef".toCharArray()
    private val NONCE_CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray()

    // Pre-compiled regexes for zero runtime compilation overhead
    private val REGEX_KOORA_BASE = Regex("""var\s+base\s*=\s*['"](https?://[^'"]+)['"]""")
    private val REGEX_PLAYER_HOST = Regex("""var\s+PLAYER_HOST\s*=\s*['"]([^'"]+)['"]""")
    private val REGEX_PID = Regex("""var\s+pid\s*=\s*['"]([^'"]+)['"]""")
    private val REGEX_P_PARAM = Regex("""[?&]p=([A-Za-z0-9]{1,32})""")
    private val REGEX_PATH_PREFIX = Regex("""location\.replace\(\s*['"]https://['"]\s*\+\s*PLAYER_HOST\s*\+\s*['"]([^'"]+)['"]""")
    private val REGEX_PATH_MID = Regex("""\+\s*pid\s*\+\s*['"]([^'"]+)['"]\s*\+\s*encodeURIComponent""")
    private val REGEX_PLAYER_SRC_CONCAT = Regex(
        """__playerSrc\s*=\s*['"]([^'"]+)['"]\s*\+\s*encodeURIComponent\([^)]+\)\s*\+\s*['"]([^'"]+)['"]"""
    )
    private val REGEX_PLAYER_SRC_DIRECT = Regex("""__playerSrc\s*=\s*['"](https?://[^'"]+)['"]""")
    private val REGEX_IFRAME_SRC = Regex("""<iframe[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
    private val REGEX_VAR_0X = Regex("""var\s+_0x\s*=\s*["']([^"']+)["']""")
    private val REGEX_VAR_K = Regex("""var\s+k\s*=\s*["']([^"']+)["']""")
    private val REGEX_VAR_E = Regex("""var\s+_e\s*=\s*["']([^"']+)["']""")
    private val REGEX_FLAG_TAG = Regex("""\[flag:[^\]]+\]""")
    private val REGEX_CFW_PREFIX = Regex("""^(cfw\d+)/(.+)$""")

    suspend fun resolveMatchStreams(watchUrl: String, fallbackMatchId: String?): StreamResolutionResult {
        if (watchUrl.isBlank()) {
            return StreamResolutionResult(
                servers = emptyList(),
                externalMatchId = fallbackMatchId,
                kooraApiBase = "https://www.koora-l.live",
                errorMessage = "رابط البث غير متوفر"
            )
        }

        val normalizedWatchUrl = if (watchUrl.startsWith("http")) watchUrl else "https://tvsiir.co/${watchUrl.trimStart('/')}"

        return try {
            val hop1Html = SirTvNetworkClient.fetchText(normalizedWatchUrl, referer = SirTvNetworkClient.BASE_URL)
            val matchId = SirTvHtmlParser.extractExternalMatchId(normalizedWatchUrl) ?: fallbackMatchId

            val wrapperUrl = extractRedirectWrapperUrl(hop1Html, normalizedWatchUrl, matchId)
                ?: normalizedWatchUrl

            val wrapperHtml = if (wrapperUrl != normalizedWatchUrl) {
                SirTvNetworkClient.fetchText(wrapperUrl, referer = normalizedWatchUrl)
            } else {
                hop1Html
            }

            val kooraApiBase = REGEX_KOORA_BASE.find(wrapperHtml)?.groupValues?.get(1)
                ?: "https://www.koora-l.live"

            val playerSrc = extractPlayerSrc(wrapperHtml, matchId)
            if (playerSrc == null) {
                return StreamResolutionResult(
                    servers = emptyList(),
                    externalMatchId = matchId,
                    kooraApiBase = kooraApiBase,
                    errorMessage = "البث غير متاح حالياً"
                )
            }

            val playerHtml = SirTvNetworkClient.fetchText(playerSrc, referer = wrapperUrl)
            val playerUri = URI(playerSrc)
            val playerOrigin = "${playerUri.scheme}://${playerUri.host}"
            val playerReferer = "$playerOrigin/"

            val servers = parsePlayerServers(playerHtml, playerReferer, playerOrigin)

            StreamResolutionResult(
                servers = servers,
                externalMatchId = matchId,
                kooraApiBase = kooraApiBase,
                errorMessage = if (servers.isEmpty()) "لا توجد سيرفرات متاحة" else null
            )
        } catch (_: Exception) {
            StreamResolutionResult(
                servers = emptyList(),
                externalMatchId = fallbackMatchId,
                kooraApiBase = "https://www.koora-l.live",
                errorMessage = "تعذر الاتصال بالخادم"
            )
        }
    }

    private fun extractRedirectWrapperUrl(html: String, sourceUrl: String, matchId: String?): String? {
        if (html.contains("__playerSrc")) return null

        val playerHost = REGEX_PLAYER_HOST.find(html)?.groupValues?.get(1) ?: return null
        var pid = REGEX_PID.find(html)?.groupValues?.get(1) ?: "87351"

        val ppParam = REGEX_P_PARAM.find(sourceUrl)?.groupValues?.get(1)
        if (!ppParam.isNullOrBlank()) {
            pid = ppParam
        }

        val m = matchId ?: return null
        val pathPrefix = REGEX_PATH_PREFIX.find(html)?.groupValues?.get(1) ?: "/hard/2908c7d4425d"
        val pathMid = REGEX_PATH_MID.find(html)?.groupValues?.get(1) ?: ".html?match="

        return "https://$playerHost$pathPrefix$pid$pathMid${URLEncoder.encode(m, "UTF-8")}"
    }

    private fun extractPlayerSrc(html: String, matchId: String?): String? {
        val concatMatch = REGEX_PLAYER_SRC_CONCAT.find(html)
        if (concatMatch != null && !matchId.isNullOrBlank()) {
            return concatMatch.groupValues[1] + URLEncoder.encode(matchId, "UTF-8") + concatMatch.groupValues[2]
        }

        val directMatch = REGEX_PLAYER_SRC_DIRECT.find(html)
        if (directMatch != null) return directMatch.groupValues[1]

        return REGEX_IFRAME_SRC.find(html)?.groupValues?.get(1)
    }

    private fun parsePlayerServers(
        playerHtml: String,
        referer: String,
        origin: String
    ): List<StreamServer> {
        val encodedConfig = REGEX_VAR_0X.find(playerHtml)?.groupValues?.get(1) ?: return emptyList()
        val xorKey = REGEX_VAR_K.find(playerHtml)?.groupValues?.get(1) ?: "k9f2m7x1"
        val encodedSecret = REGEX_VAR_E.find(playerHtml)?.groupValues?.get(1) ?: return emptyList()

        val configJsonStr = xorDecodeBase64(encodedConfig, xorKey)
        val secret = String(Base64.decode(encodedSecret, Base64.DEFAULT), Charsets.UTF_8)
        val config = JSONObject(configJsonStr)

        val activeDomains = mutableListOf<String>()
        config.optJSONArray("activeDomains")?.let { arr ->
            for (i in 0 until arr.length()) {
                val d = arr.optString(i)
                if (d.isNotBlank()) activeDomains.add(if (d.endsWith("/")) d else "$d/")
            }
        }
        if (activeDomains.isEmpty()) activeDomains.addAll(defaultActiveDomains)

        val cfDomains = mutableListOf<String>()
        config.optJSONArray("cfDomains")?.let { arr ->
            for (i in 0 until arr.length()) {
                val d = arr.optString(i)
                if (d.isNotBlank()) cfDomains.add(if (d.endsWith("/")) d else "$d/")
            }
        }

        val cfPools = config.optJSONObject("cfPools")
        val tabs = config.optJSONArray("tabs") ?: return emptyList()

        val servers = ArrayList<StreamServer>(tabs.length())
        for (i in 0 until tabs.length()) {
            val tab = tabs.getJSONObject(i)
            val rawName = tab.optString("name", "Server ${i + 1}")
                .replace(REGEX_FLAG_TAG, "")
                .trim()
                .ifBlank { "سيرفر ${i + 1}" }

            val rawPath = tab.optString("mobile_path").ifBlank { tab.optString("path") }
            if (rawPath.isBlank()) continue

            val candidates = buildSignedUrlsForPath(
                rawPath = rawPath,
                activeDomains = activeDomains,
                cfDomains = cfDomains,
                cfPools = cfPools,
                secret = secret
            )
            if (candidates.isNotEmpty()) {
                servers.add(
                    StreamServer(
                        name = rawName,
                        streamUrl = candidates.first(),
                        fallbackUrls = candidates.drop(1),
                        referer = referer,
                        origin = origin,
                        isHls = true
                    )
                )
            }
        }
        return servers
    }

    private fun buildSignedUrlsForPath(
        rawPath: String,
        activeDomains: List<String>,
        cfDomains: List<String>,
        cfPools: JSONObject?,
        secret: String
    ): List<String> {
        val sid = randomHex(32)
        val nonce = randomNonce(10)
        val ts = System.currentTimeMillis() / 1000L

        var path = rawPath.trimStart('/')

        val cfwMatch = REGEX_CFW_PREFIX.find(path)
        if (cfwMatch != null && cfPools != null) {
            val poolArr = cfPools.optJSONArray(cfwMatch.groupValues[1])
            if (poolArr != null && poolArr.length() > 0) {
                val base = poolArr.optString(Random.nextInt(poolArr.length())).trimEnd('/')
                path = "$base/kooora/${cfwMatch.groupValues[2]}"
            }
        }

        if (path.startsWith("http://") || path.startsWith("https://")) {
            if (path.contains("cloudfront.net") && path.contains("/kooora/")) {
                val cleanUrl = path.substringBefore("?")
                val uri = URI(cleanUrl)
                val segs = uri.path.split("/").filter { it.isNotBlank() }
                var tokenPath = segs.joinToString("/")
                if (tokenPath.endsWith(".m3u8")) tokenPath = tokenPath.removeSuffix(".m3u8")
                val token = md5(tokenPath + sid + secret)
                return listOf("$cleanUrl?ts=$ts&nonce=$nonce&token=$token&sid=$sid")
            }
            return listOf(path)
        }

        var stripped = path
        if (stripped.startsWith("kooora/")) stripped = stripped.removePrefix("kooora/")
        if (stripped.startsWith("lc/")) stripped = "loco/" + stripped.removePrefix("lc/")

        var useCf = false
        val rewritten = when {
            stripped.startsWith("nmx/") -> "kooora/" + stripped.removePrefix("nmx/") + "_nmx"
            stripped.startsWith("adx/") -> "kooora/" + stripped.removePrefix("adx/") + "_adx"
            stripped.startsWith("tvv/") -> "kooora/" + stripped.removePrefix("tvv/") + "_tvv"
            stripped.startsWith("ttd/") -> "kooora/" + stripped.removePrefix("ttd/") + "_ttd"
            stripped.startsWith("am/") -> "kooora/" + stripped.removePrefix("am/") + "_hlv"
            stripped.startsWith("tw/") -> "kooora/" + stripped.removePrefix("tw/") + "_hlv"
            stripped.startsWith("mx/") -> "kooora/" + stripped.removePrefix("mx/") + "_mux"
            stripped.startsWith("bg/") -> "kooora/" + stripped.removePrefix("bg/") + "_bg"
            stripped.startsWith("kc/") -> "kooora/" + stripped.removePrefix("kc/") + "_kc"
            stripped.startsWith("loco/") -> "kooora/" + stripped.removePrefix("loco/") + "_loco"
            stripped.startsWith("sc/") -> "kooora/" + stripped.removePrefix("sc/") + "_sc"
            stripped.startsWith("cf/") -> {
                useCf = true
                "kooora/" + stripped.removePrefix("cf/")
            }
            else -> path
        }.trimStart('/').removeSuffix(".m3u8")

        if (rewritten.startsWith("snrt/")) {
            return activeDomains.map { "${it}$rewritten" }
        }

        val tokenPath = if (rewritten.startsWith("kooora/")) rewritten else "kooora/$rewritten"
        val token = md5(tokenPath + sid + secret)
        val domains = if (useCf && cfDomains.isNotEmpty()) cfDomains + activeDomains else activeDomains

        return domains.map { domain ->
            "${domain}$rewritten?ts=$ts&nonce=$nonce&token=$token&sid=$sid"
        }
    }

    private fun xorDecodeBase64(b64: String, key: String): String {
        val raw = Base64.decode(b64, Base64.DEFAULT)
        val out = CharArray(raw.size)
        val kLen = key.length
        for (i in raw.indices) {
            out[i] = ((raw[i].toInt() and 0xFF) xor key[i % kLen].code).toChar()
        }
        return String(out)
    }

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        val chars = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = HEX_CHARS[v ushr 4]
            chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(chars)
    }

    private fun randomHex(len: Int): String {
        val chars = CharArray(len)
        for (i in 0 until len) chars[i] = HEX_CHARS[Random.nextInt(HEX_CHARS.size)]
        return String(chars)
    }

    private fun randomNonce(len: Int): String {
        val chars = CharArray(len)
        for (i in 0 until len) chars[i] = NONCE_CHARS[Random.nextInt(NONCE_CHARS.size)]
        return String(chars)
    }
}
