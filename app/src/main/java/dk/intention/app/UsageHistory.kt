package dk.intention.app

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Reads the phone's own usage history (needs "Usage access") to find the real daily screen time. */
object UsageHistory {
    data class Result(val minutesPerDay: Int, val days: Int)

    private const val DAY = 24L * 60 * 60 * 1000

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openSettings(ctx: Context) {
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
        try {
            ctx.startActivity(direct)
        } catch (e: Exception) {
            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    /** Launchers, system UI, keyboards and Intention itself don't count as screen time. */
    private fun excluded(ctx: Context): Set<String> {
        val pm = ctx.packageManager
        val home = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }
        val keyboards = ctx.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList
            ?.map { it.packageName }.orEmpty()
        return (home + keyboards + listOf("com.android.systemui", ctx.packageName)).toSet()
    }

    private fun startOfDay(day: Long, zone: ZoneId): Long =
        java.time.LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * Exact unlocked-screen minutes per day from [fromDay] until now, built from the phone's
     * app-switch events (launcher, keyboard and system UI excluded). Null without usage access.
     */
    /** Unlocked-screen minutes per day, without the apps the user chose not to count. */
    fun minutesPerDay(ctx: Context, fromDay: Long): Map<Long, Int>? {
        val skip = ScreenExclusions.get(ctx)
        return perAppPerDay(ctx, fromDay)?.mapValues { (_, apps) ->
            (apps.filterKeys { it !in skip }.values.sum() / 60_000).toInt()
        }
    }

    /**
     * Milliseconds per app per day from [fromDay] until now, built from the phone's app-switch
     * events (launcher, keyboard and system UI never count). Null without usage access.
     */
    fun perAppPerDay(ctx: Context, fromDay: Long): Map<Long, Map<String, Long>>? {
        if (!hasAccess(ctx)) return null
        return try {
            val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return null
            val zone = ZoneId.systemDefault()
            val end = System.currentTimeMillis()
            val skip = excluded(ctx)
            val ms = HashMap<Long, HashMap<String, Long>>()

            fun add(pkg: String, from: Long, to: Long) {
                if (pkg in skip) return
                var a = from
                while (a < to) {
                    val day = Instant.ofEpochMilli(a).atZone(zone).toLocalDate().toEpochDay()
                    val b = minOf(to, startOfDay(day + 1, zone))
                    val forDay = ms.getOrPut(day) { HashMap() }
                    forDay[pkg] = (forDay[pkg] ?: 0L) + (b - a)
                    a = b
                }
            }

            val events = usm.queryEvents(startOfDay(fromDay, zone), end)
            val e = android.app.usage.UsageEvents.Event()
            var current: String? = null
            var since = 0L
            @Suppress("DEPRECATION")
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        current?.let { add(it, since, e.timeStamp) }
                        current = e.packageName
                        since = e.timeStamp
                    }
                    android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (e.packageName == current) {
                            add(e.packageName, since, e.timeStamp)
                            current = null
                        }
                    }
                    android.app.usage.UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    android.app.usage.UsageEvents.Event.KEYGUARD_SHOWN -> {
                        current?.let { add(it, since, e.timeStamp) }
                        current = null
                    }
                }
            }
            current?.let { add(it, since, end) }
            ms
        } catch (e: Exception) {
            null
        }
    }

    /** Average minutes per day over the last 30 days (whole days only), or null if there's no history. */
    fun averageDaily(ctx: Context): Result? = try {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val end = System.currentTimeMillis()
        val start = end - 30 * DAY
        val skip = excluded(ctx)
        val zone = ZoneId.systemDefault()
        val todayDay = today()

        // Daily buckets: precise, but the phone may only keep some of them.
        val byDay = HashMap<Long, Long>()
        usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end).orEmpty()
            .filter { it.packageName !in skip && it.totalTimeInForeground > 0 }
            .forEach { s ->
                val day = Instant.ofEpochMilli(s.firstTimeStamp).atZone(zone).toLocalDate().toEpochDay()
                if (day != todayDay) byDay[day] = (byDay[day] ?: 0L) + s.totalTimeInForeground
            }

        if (byDay.size >= 5) {
            Result((byDay.values.average() / 60_000).roundToInt(), byDay.size)
        } else {
            // Fall back to weekly buckets for the month.
            val byWeek = HashMap<Long, Long>()
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, start, end).orEmpty()
                .filter { it.packageName !in skip && it.totalTimeInForeground > 0 }
                .forEach { s -> byWeek[s.firstTimeStamp] = (byWeek[s.firstTimeStamp] ?: 0L) + s.totalTimeInForeground }
            if (byWeek.isEmpty()) {
                if (byDay.isEmpty()) null else Result((byDay.values.average() / 60_000).roundToInt(), byDay.size)
            } else {
                val days = byWeek.size * 7
                Result((byWeek.values.sum().toDouble() / days / 60_000).roundToInt(), days)
            }
        }
    } catch (e: Exception) {
        null
    }
}

/** Screen time per day: the phone's own history when allowed, otherwise what Intention measured itself. */
object ScreenTime {
    private var cache: Pair<Long, Map<Long, Int>>? = null

    fun minutesByDay(ctx: Context, days: List<Long>): Map<Long, Int> {
        val fromPhone = UsageHistory.minutesPerDay(ctx, days.minOrNull() ?: today())
        val own = Stats.load(ctx)
        return days.associateWith { d ->
            fromPhone?.get(d) ?: ((own[d]?.get(Stats.SCREEN)?.seconds ?: 0) / 60)
        }
    }

    fun invalidate() {
        cache = null
    }

    /** Today's minutes, cached for 30 seconds (the dashboard asks often). */
    fun today(ctx: Context): Int {
        val t = today()
        val now = System.currentTimeMillis()
        cache?.let { (at, map) -> if (now - at < 30_000 && map.containsKey(t)) return map[t] ?: 0 }
        val map = minutesByDay(ctx, listOf(t))
        cache = now to map
        return map[t] ?: 0
    }
}

/** Apps the user chose not to count as screen time (e.g. Maps while driving). */
object ScreenExclusions {
    private const val PREFS = "screen"
    private const val KEY = "excluded"

    fun get(ctx: Context): Set<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY, emptySet()).orEmpty()

    fun set(ctx: Context, pkg: String, excluded: Boolean) {
        val next = get(ctx).toMutableSet().apply { if (excluded) add(pkg) else remove(pkg) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY, next).apply()
        ScreenTime.invalidate()
    }
}
