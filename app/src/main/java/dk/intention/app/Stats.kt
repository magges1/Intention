package dk.intention.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Daily usage per app: opens, seconds in the app, and times the prompt was closed without opening. */
object Stats {
    data class Day(val opens: Int = 0, val seconds: Int = 0, val stopped: Int = 0) {
        operator fun plus(o: Day) = Day(opens + o.opens, seconds + o.seconds, stopped + o.stopped)
    }

    /** Pseudo-package for total unlocked screen time. */
    const val SCREEN = "__screen__"

    private const val PREFS = "stats"
    private const val KEY = "days"
    private const val KEEP_DAYS = 28
    private val lock = Any()

    /** epochDay -> pkg -> Day */
    fun load(ctx: Context): Map<Long, Map<String, Day>> = synchronized(lock) {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyMap()
        try {
            val o = JSONObject(raw)
            o.keys().asSequence().associate { dayKey ->
                val d = o.getJSONObject(dayKey)
                dayKey.toLong() to d.keys().asSequence().associateWith { pkg ->
                    val a = d.getJSONArray(pkg)
                    Day(a.optInt(0), a.optInt(1), a.optInt(2))
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun add(ctx: Context, pkg: String, opens: Int = 0, seconds: Int = 0, stopped: Int = 0, day: Long = today()) =
        synchronized(lock) {
            val all = load(ctx).toMutableMap()
            val forDay = all[day].orEmpty().toMutableMap()
            forDay[pkg] = (forDay[pkg] ?: Day()) + Day(opens, seconds, stopped)
            all[day] = forDay
            val cutoff = day - KEEP_DAYS
            val out = JSONObject()
            all.filterKeys { it > cutoff }.forEach { (d, apps) ->
                val dj = JSONObject()
                apps.forEach { (p, v) -> dj.put(p, JSONArray().put(v.opens).put(v.seconds).put(v.stopped)) }
                out.put(d.toString(), dj)
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, out.toString()).apply()
        }
}

internal fun durationText(seconds: Int): String {
    val min = seconds / 60
    return when {
        seconds in 1..59 -> "<1 min"
        min < 60 -> "$min min"
        else -> "${min / 60} ${t(R.string.unit_h)} ${min % 60} min"
    }
}
