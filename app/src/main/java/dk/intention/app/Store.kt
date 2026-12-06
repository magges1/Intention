package dk.intention.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal fun today(): Long = LocalDate.now().toEpochDay()

/** An app you limit: [opensAllowed] opens per rolling [windowHours], each lasting [sessionMinutes]. */
data class TrackedApp(
    val pkg: String,
    val label: String,
    val opensAllowed: Int = 2,
    val windowHours: Int = 24,
    val sessionMinutes: Int = 10,
    /** First day (epoch day) of the current streak. Days before today since then are kept days. */
    val streakSince: Long = today(),
    val bestStreak: Int = 0,
) {
    fun streak(day: Long = today()): Int = (day - streakSince).coerceAtLeast(0).toInt()
    fun best(day: Long = today()): Int = maxOf(bestStreak, streak(day))

    /** The intention was broken today: streak restarts tomorrow. */
    fun broken(day: Long = today()): TrackedApp = copy(streakSince = day + 1, bestStreak = best(day))

    /** True if [other] allows more use than this. */
    fun isLooserThan(other: TrackedApp): Boolean =
        opensAllowed > other.opensAllowed || sessionMinutes > other.sessionMinutes || windowHours < other.windowHours
}

/** A daily period (minutes since midnight) where nothing can be opened. May wrap past midnight. */
data class BlockWindow(val startMin: Int, val endMin: Int) {
    fun contains(minuteOfDay: Int): Boolean =
        if (startMin <= endMin) minuteOfDay in startMin until endMin
        else minuteOfDay >= startMin || minuteOfDay < endMin

    fun label(): String =
        "%02d:%02d–%02d:%02d".format(startMin / 60, startMin % 60, endMin / 60, endMin % 60)
}

data class AppState(
    val apps: List<TrackedApp> = emptyList(),
    val blocks: List<BlockWindow> = emptyList(),
    /** pkg -> timestamps of opens inside the current window */
    val opens: Map<String, List<Long>> = emptyMap(),
    /** pkg -> time the current session ends */
    val sessions: Map<String, Long> = emptyMap(),
)

object Store {
    private const val PREFS = "intention"
    private const val KEY = "state"
    private val lock = Any()

    fun load(ctx: Context): AppState = synchronized(lock) {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return AppState()
        try {
            parse(JSONObject(raw))
        } catch (e: Exception) {
            AppState()
        }
    }

    fun update(ctx: Context, change: (AppState) -> AppState): AppState = synchronized(lock) {
        val next = change(load(ctx))
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, toJson(next).toString())
            .commit()
        IntentionWidget.update(ctx)
        next
    }

    private fun toJson(s: AppState): JSONObject {
        val apps = JSONArray()
        s.apps.forEach { a ->
            apps.put(
                JSONObject()
                    .put("pkg", a.pkg)
                    .put("label", a.label)
                    .put("opens", a.opensAllowed)
                    .put("hours", a.windowHours)
                    .put("minutes", a.sessionMinutes)
                    .put("since", a.streakSince)
                    .put("best", a.bestStreak)
            )
        }
        val blocks = JSONArray()
        s.blocks.forEach { b -> blocks.put(JSONObject().put("start", b.startMin).put("end", b.endMin)) }
        val history = JSONObject()
        s.opens.forEach { (pkg, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            history.put(pkg, arr)
        }
        val sessions = JSONObject()
        s.sessions.forEach { (pkg, end) -> sessions.put(pkg, end) }
        return JSONObject()
            .put("apps", apps)
            .put("blocks", blocks)
            .put("history", history)
            .put("sessions", sessions)
    }

    private fun parse(o: JSONObject): AppState {
        val now = today()
        val apps = o.optJSONArray("apps")?.let { arr ->
            (0 until arr.length()).map { i ->
                val a = arr.getJSONObject(i)
                TrackedApp(
                    pkg = a.getString("pkg"),
                    label = a.getString("label"),
                    opensAllowed = a.optInt("opens", 2),
                    windowHours = a.optInt("hours", 24),
                    sessionMinutes = a.optInt("minutes", 10),
                    streakSince = a.optLong("since", now),
                    bestStreak = a.optInt("best", 0),
                )
            }
        } ?: emptyList()

        val blocks = o.optJSONArray("blocks")?.let { arr ->
            (0 until arr.length()).map { i ->
                val b = arr.getJSONObject(i)
                BlockWindow(b.getInt("start"), b.getInt("end"))
            }
        } ?: emptyList()

        val history = o.optJSONObject("history")?.let { h ->
            h.keys().asSequence().associateWith { k ->
                val arr = h.getJSONArray(k)
                (0 until arr.length()).map { arr.getLong(it) }
            }
        } ?: emptyMap()

        val sessions = o.optJSONObject("sessions")?.let { s ->
            s.keys().asSequence().associateWith { s.getLong(it) }
        } ?: emptyMap()

        return AppState(apps, blocks, history, sessions)
    }
}
