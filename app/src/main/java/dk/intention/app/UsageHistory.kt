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
