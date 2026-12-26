package br.com.placarflutuante.nba

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Game(val id: String, val away: String, val home: String, val awayName: String, val homeName: String, val awayScore: Int, val homeScore: Int, val status: String) {
    val total: Int get() = awayScore + homeScore
    val label: String get() = "$away x $home"
}

object NbaApi {
    private const val ENDPOINT = "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard"
    fun games(date: String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())): List<Game> {
        val c = (URL("$ENDPOINT?dates=$date").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000; readTimeout = 10000; requestMethod = "GET"
            setRequestProperty("User-Agent", "NBAOverlay/1.0")
        }
        try {
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val events = json.optJSONArray("events") ?: return emptyList()
            val result = mutableListOf<Game>()
            for (i in 0 until events.length()) {
                val event = events.getJSONObject(i)
                val comp = event.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                val competitors = comp.optJSONArray("competitors") ?: continue
                var home: JSONObject? = null; var away: JSONObject? = null
                for (j in 0 until competitors.length()) {
                    val team = competitors.getJSONObject(j)
                    if (team.optString("homeAway") == "home") home = team else away = team
                }
                if (home == null || away == null) continue
                fun short(t: JSONObject) = t.optJSONObject("team")?.optString("abbreviation", "??") ?: "??"
                fun name(t: JSONObject) = t.optJSONObject("team")?.optString("displayName", short(t)) ?: short(t)
                val status = event.optJSONObject("status")?.optJSONObject("type")?.optString("shortDetail", "") ?: ""
                result += Game(event.optString("id"), short(away!!), short(home!!), name(away!!), name(home!!), away!!.optString("score", "0").toIntOrNull() ?: 0, home!!.optString("score", "0").toIntOrNull() ?: 0, status)
            }
            return result
        } finally { c.disconnect() }
    }
    fun game(id: String, date: String): Game? = games(date).firstOrNull { it.id == id }
}
