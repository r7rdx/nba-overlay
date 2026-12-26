package br.com.placarflutuante.nba

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class Game(
    val id: String,
    val away: String,
    val home: String,
    val awayFullName: String = "",
    val homeFullName: String = "",
    val awayLogoUrl: String = "",
    val homeLogoUrl: String = "",
    val awayScore: Int = 0,
    val homeScore: Int = 0,
    val status: String = "",
    val periodLabel: String = "",
    val clock: String = "",
    val startTimeBrt: String = "",
    val isFinal: Boolean = false,
    val isLive: Boolean = false
) {
    val label: String
        get() = "$away x $home"

    val fullLabel: String
        get() = "${awayFullName.ifBlank { away }} vs ${homeFullName.ifBlank { home }}"

    val timingLine: String
        get() = when {
            isLive && periodLabel.isNotBlank() && clock.isNotBlank() -> "$periodLabel • $clock"
            isLive && periodLabel.isNotBlank() -> periodLabel
            isFinal -> "Final"
            status.isNotBlank() -> status
            startTimeBrt.isNotBlank() -> startTimeBrt
            else -> "Agendado"
        }
}

object NbaApi {
    private const val SCOREBOARD_URL =
        "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard?dates="

    fun games(dateYyyyMmDd: String): List<Game> {
        val raw = getJson("$SCOREBOARD_URL$dateYyyyMmDd") ?: return emptyList()
        val root = JSONObject(raw)
        val events = root.optJSONArray("events") ?: return emptyList()
        val result = mutableListOf<Game>()

        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val id = ev.optString("id", "")
            val dateIso = ev.optString("date", "")
            val startBrt = formatIsoToBrt(dateIso)

            val comp = ev.optJSONArray("competitions")?.optJSONObject(0)
            val competitors = comp?.optJSONArray("competitors")

            var awayAbbr = "AWY"
            var homeAbbr = "HME"
            var awayFull = "Visitante"
            var homeFull = "Mandante"
            var awayLogo = ""
            var homeLogo = ""
            var awayScore = 0
            var homeScore = 0

            if (competitors != null) {
                for (c in 0 until competitors.length()) {
                    val item = competitors.optJSONObject(c) ?: continue
                    val side = item.optString("homeAway", "")
                    val team = item.optJSONObject("team")
                    val abbr = team?.optString("abbreviation", "")?.ifBlank { null }
                        ?: team?.optString("shortDisplayName", "TEAM") ?: "TEAM"
                    val fullName = team?.optString("displayName", "")?.ifBlank { null }
                        ?: team?.optString("shortDisplayName", abbr) ?: abbr
                    val logo = team?.optString("logo", "") ?: ""
                    val score = item.optString("score", "0").toIntOrNull() ?: 0

                    if (side == "away") {
                        awayAbbr = abbr
                        awayFull = fullName
                        awayLogo = logo
                        awayScore = score
                    } else if (side == "home") {
                        homeAbbr = abbr
                        homeFull = fullName
                        homeLogo = logo
                        homeScore = score
                    }
                }
            }

            val statusObj = comp?.optJSONObject("status") ?: ev.optJSONObject("status")
            val typeObj = statusObj?.optJSONObject("type")
            val state = typeObj?.optString("state", "pre") ?: "pre"
            val shortDetail = typeObj?.optString("shortDetail", "") ?: ""
            val detail = typeObj?.optString("detail", "") ?: ""
            val period = statusObj?.optInt("period", 0) ?: 0
            val rawClock = statusObj?.optString("displayClock", "") ?: ""

            val isLive = state == "in"
            val isFinal = state == "post"

            val periodLabel = when {
                detail.contains("Halftime", true) || shortDetail.contains("Half", true) -> "Intervalo"
                period in 1..4 -> "${period}º Q"
                period > 4 -> "OT${period - 4}"
                else -> ""
            }

            val clock = if (periodLabel == "Intervalo" || isFinal) "" else rawClock

            val statusText = when {
                isLive && periodLabel == "Intervalo" -> "Intervalo • $startBrt"
                isLive && periodLabel.isNotBlank() && clock.isNotBlank() -> "$periodLabel • $clock"
                isLive && periodLabel.isNotBlank() -> periodLabel
                isFinal -> "Encerrado"
                startBrt.isNotBlank() -> "$startBrt BRT"
                shortDetail.isNotBlank() -> shortDetail
                else -> "Agendado"
            }

            result.add(
                Game(
                    id = id,
                    away = awayAbbr,
                    home = homeAbbr,
                    awayFullName = awayFull,
                    homeFullName = homeFull,
                    awayLogoUrl = awayLogo,
                    homeLogoUrl = homeLogo,
                    awayScore = awayScore,
                    homeScore = homeScore,
                    status = statusText,
                    periodLabel = periodLabel,
                    clock = clock,
                    startTimeBrt = if (startBrt.isNotBlank()) "$startBrt BRT" else "",
                    isFinal = isFinal,
                    isLive = isLive
                )
            )
        }
        return result
    }

    fun gameById(dateYyyyMmDd: String, gameId: String): Game? =
        games(dateYyyyMmDd).firstOrNull { it.id == gameId }

    private fun formatIsoToBrt(iso: String): String {
        if (iso.isBlank()) return ""
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (p in patterns) {
            try {
                val parser = SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = parser.parse(iso) ?: continue
                val brt = SimpleDateFormat("HH:mm", Locale("pt", "BR")).apply {
                    timeZone = TimeZone.getTimeZone("America/Sao_Paulo")
                }
                return brt.format(date)
            } catch (_: Exception) {
            }
        }
        return ""
    }

    private fun getJson(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
