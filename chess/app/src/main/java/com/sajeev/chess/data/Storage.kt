package com.sajeev.chess.data

import android.content.Context
import com.sajeev.chess.engine.Level
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.ui.theme.ThemeId
import org.json.JSONArray
import org.json.JSONObject

enum class Appearance(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class AnimSpeed(val label: String, val scale: Float) { FAST("Fast", 0.6f), SMOOTH("Smooth", 1f), RELAXED("Relaxed", 1.45f), OFF("Off", 0f) }

enum class Mode { COMPUTER, TWO_PLAYER }

/** Side choice when starting a game against the computer. */
enum class SideChoice(val label: String) { WHITE("White"), RANDOM("Random"), BLACK("Black") }

data class ClockConfig(val minutes: Int, val increment: Int) {
    val enabled: Boolean get() = minutes > 0
    val label: String get() = when {
        !enabled -> "None"
        increment > 0 -> "$minutes | $increment"
        else -> "$minutes min"
    }

    companion object {
        val NONE = ClockConfig(0, 0)
        val OPTIONS = listOf(NONE, ClockConfig(1, 0), ClockConfig(3, 0), ClockConfig(3, 2), ClockConfig(5, 0), ClockConfig(5, 3), ClockConfig(10, 0), ClockConfig(10, 5), ClockConfig(15, 10))
    }
}

data class Settings(
    val theme: ThemeId = ThemeId.AURORA,
    val appearance: Appearance = Appearance.SYSTEM,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val showLegal: Boolean = true,
    val showEval: Boolean = true,
    val showThreats: Boolean = true,
    val autoFlip: Boolean = false,
    val faceToFace: Boolean = false,
    val animSpeed: AnimSpeed = AnimSpeed.SMOOTH,
    val tutorialSeen: Boolean = false,
    val lastLevel: Level = Level.MEDIUM,
    val lastSide: SideChoice = SideChoice.WHITE,
    val lastClock: ClockConfig = ClockConfig.NONE,
    val lastClock2p: ClockConfig = ClockConfig.NONE,
)

/** The game in progress, saved after every move. */
data class SavedGame(
    val mode: Mode,
    val level: Level,
    val humanColor: Int,
    val startFen: String,
    val moves: List<String>,
    val clock: ClockConfig,
    val clockMs: LongArray,
    val assisted: Boolean,
    val flipped: Boolean,
    val startedAt: Long,
)

/** A finished game kept in the history. */
data class GameRecord(
    val id: Long,
    val mode: Mode,
    val level: Level,
    val humanColor: Int,
    val startFen: String,
    val moves: List<String>,
    val result: String,
    val reason: String,
    val winner: Int?,
    val assisted: Boolean,
    val endedAt: Long,
) {
    /** WIN / LOSS / DRAW from the human's point of view (two-player games: from White's). */
    val personalResult: String get() = when {
        winner == null -> "DRAW"
        winner == humanColor -> "WIN"
        else -> "LOSS"
    }
}

data class LevelStats(val won: Int = 0, val drawn: Int = 0, val lost: Int = 0, val assisted: Int = 0) {
    val played: Int get() = won + drawn + lost
}

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("chess", Context.MODE_PRIVATE)

    fun loadSettings(): Settings {
        val d = Settings()
        fun <T : Enum<T>> enumOf(key: String, values: Array<T>, def: T): T =
            prefs.getString(key, null)?.let { n -> values.firstOrNull { it.name == n } } ?: def
        return Settings(
            theme = enumOf("theme", ThemeId.entries.toTypedArray(), d.theme),
            appearance = enumOf("appearance", Appearance.entries.toTypedArray(), d.appearance),
            sound = prefs.getBoolean("sound", d.sound),
            vibration = prefs.getBoolean("vibration", d.vibration),
            showLegal = prefs.getBoolean("showLegal", d.showLegal),
            showEval = prefs.getBoolean("showEval", d.showEval),
            showThreats = prefs.getBoolean("showThreats", d.showThreats),
            autoFlip = prefs.getBoolean("autoFlip", d.autoFlip),
            faceToFace = prefs.getBoolean("faceToFace", d.faceToFace),
            animSpeed = enumOf("animSpeed", AnimSpeed.entries.toTypedArray(), d.animSpeed),
            tutorialSeen = prefs.getBoolean("tutorialSeen", d.tutorialSeen),
            lastLevel = enumOf("lastLevel", Level.entries.toTypedArray(), d.lastLevel),
            lastSide = enumOf("lastSide", SideChoice.entries.toTypedArray(), d.lastSide),
            lastClock = ClockConfig(prefs.getInt("lastClockMin", 0), prefs.getInt("lastClockInc", 0)),
            lastClock2p = ClockConfig(prefs.getInt("lastClock2pMin", 0), prefs.getInt("lastClock2pInc", 0)),
        )
    }

    fun saveSettings(s: Settings) {
        prefs.edit()
            .putString("theme", s.theme.name)
            .putString("appearance", s.appearance.name)
            .putBoolean("sound", s.sound)
            .putBoolean("vibration", s.vibration)
            .putBoolean("showLegal", s.showLegal)
            .putBoolean("showEval", s.showEval)
            .putBoolean("showThreats", s.showThreats)
            .putBoolean("autoFlip", s.autoFlip)
            .putBoolean("faceToFace", s.faceToFace)
            .putString("animSpeed", s.animSpeed.name)
            .putBoolean("tutorialSeen", s.tutorialSeen)
            .putString("lastLevel", s.lastLevel.name)
            .putString("lastSide", s.lastSide.name)
            .putInt("lastClockMin", s.lastClock.minutes).putInt("lastClockInc", s.lastClock.increment)
            .putInt("lastClock2pMin", s.lastClock2p.minutes).putInt("lastClock2pInc", s.lastClock2p.increment)
            .apply()
    }

    fun saveCurrent(g: SavedGame?) {
        if (g == null) { prefs.edit().remove("current").apply(); return }
        val o = JSONObject()
            .put("mode", g.mode.name).put("level", g.level.name).put("human", g.humanColor)
            .put("fen", g.startFen).put("moves", g.moves.joinToString(" "))
            .put("clockMin", g.clock.minutes).put("clockInc", g.clock.increment)
            .put("wms", g.clockMs[0]).put("bms", g.clockMs[1])
            .put("assisted", g.assisted).put("flipped", g.flipped).put("startedAt", g.startedAt)
        prefs.edit().putString("current", o.toString()).apply()
    }

    fun loadCurrent(): SavedGame? = runCatching {
        val o = JSONObject(prefs.getString("current", null) ?: return null)
        SavedGame(
            mode = Mode.valueOf(o.getString("mode")),
            level = Level.valueOf(o.getString("level")),
            humanColor = o.optInt("human", WHITE),
            startFen = o.getString("fen"),
            moves = o.optString("moves").split(' ').filter { it.isNotBlank() },
            clock = ClockConfig(o.optInt("clockMin"), o.optInt("clockInc")),
            clockMs = longArrayOf(o.optLong("wms"), o.optLong("bms")),
            assisted = o.optBoolean("assisted"),
            flipped = o.optBoolean("flipped"),
            startedAt = o.optLong("startedAt", System.currentTimeMillis()),
        )
    }.getOrNull()

    fun history(): List<GameRecord> = runCatching {
        val arr = JSONArray(prefs.getString("history", "[]"))
        (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                GameRecord(
                    id = o.getLong("id"),
                    mode = Mode.valueOf(o.getString("mode")),
                    level = Level.valueOf(o.getString("level")),
                    humanColor = o.optInt("human", WHITE),
                    startFen = o.getString("fen"),
                    moves = o.optString("moves").split(' ').filter { it.isNotBlank() },
                    result = o.optString("result"),
                    reason = o.optString("reason"),
                    winner = if (o.has("winner")) o.getInt("winner") else null,
                    assisted = o.optBoolean("assisted"),
                    endedAt = o.optLong("endedAt"),
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    /** Adds a finished game (keeps the 50 most recent) and updates the per-level stats. */
    fun addToHistory(r: GameRecord) {
        val list = (listOf(r) + history()).take(50)
        val arr = JSONArray()
        for (g in list) {
            val o = JSONObject()
                .put("id", g.id).put("mode", g.mode.name).put("level", g.level.name).put("human", g.humanColor)
                .put("fen", g.startFen).put("moves", g.moves.joinToString(" ")).put("result", g.result)
                .put("reason", g.reason).put("assisted", g.assisted).put("endedAt", g.endedAt)
            if (g.winner != null) o.put("winner", g.winner)
            arr.put(o)
        }
        val e = prefs.edit().putString("history", arr.toString())
        val key = if (r.mode == Mode.TWO_PLAYER) "stat_2p" else "stat_${r.level.name}"
        val field = when (r.personalResult) { "WIN" -> "won"; "LOSS" -> "lost"; else -> "drawn" }
        e.putInt("${key}_$field", prefs.getInt("${key}_$field", 0) + 1)
        if (r.assisted) e.putInt("${key}_assisted", prefs.getInt("${key}_assisted", 0) + 1)
        e.apply()
    }

    fun stats(level: Level?): LevelStats {
        val key = if (level == null) "stat_2p" else "stat_${level.name}"
        return LevelStats(prefs.getInt("${key}_won", 0), prefs.getInt("${key}_drawn", 0), prefs.getInt("${key}_lost", 0), prefs.getInt("${key}_assisted", 0))
    }
}
