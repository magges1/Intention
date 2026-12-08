package dk.intention.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.abs

/** Evening recap every day at 21:00; on Sundays a recap of the whole week. */
object Recap {
    private const val HOUR = 21
    private const val CHANNEL = "recap"
    private const val ACTION = "dk.intention.app.RECAP"

    // ---------- scheduling

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_MONTH, 1)
        }
        val pi = PendingIntent.getBroadcast(
            ctx, 7,
            Intent(ctx, RecapReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
    }

    // ---------- sending

    /** Whether the evening message is on (Settings). */
    fun enabled(ctx: Context): Boolean =
        ctx.getSharedPreferences("recap", Context.MODE_PRIVATE).getBoolean("enabled", true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("recap", Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply()
    }

    fun send(ctx: Context) {
        if (!enabled(ctx)) return
        val prefs = ctx.getSharedPreferences("recap", Context.MODE_PRIVATE)
        val day = today()
        if (prefs.getLong("lastDay", 0) == day) return
        val profile = Profile.load(ctx) ?: return
        val stats = Stats.load(ctx)
        screenCache = ScreenTime.minutesByDay(ctx, (0..6).map { day - it })

        val sunday = LocalDate.ofEpochDay(day).dayOfWeek == DayOfWeek.SUNDAY
        val message = (if (sunday) weekly(profile, stats, day) else daily(ctx, profile, stats, day)) ?: return

        post(ctx, message.first, message.second, weekly = sunday)
        prefs.edit().putLong("lastDay", day).apply()
    }

    private var screenCache: Map<Long, Int> = emptyMap()

    private fun screenMinutes(day: Long): Int = screenCache[day] ?: 0

    private fun daily(ctx: Context, p: Profile.Data, stats: Map<Long, Map<String, Stats.Day>>, day: Long): Pair<String, String>? {
        val screen = screenMinutes(day)
        if (screen == 0) return null // nothing measured (blocking was off)
        val saved = p.baselineMin - screen
        val stopped = stats[day].orEmpty().filterKeys { it != Stats.SCREEN }.values.sumOf { it.stopped }
        val streak = Store.load(ctx).apps.maxOfOrNull { it.streak() } ?: 0
        val streakLine = if (streak >= 2) t(R.string.recap_streak, streak) else ""
        val stoppedLine = if (stopped > 0) tp(R.plurals.recap_stopped, stopped, stopped) else ""

        return when {
            screen <= p.goalMin -> pick(R.array.recap_good_titles) to
                t(R.string.recap_good_body, long(saved), activity(saved), stoppedLine, streakLine)

            saved > 0 -> pick(R.array.recap_mid_titles) to
                t(R.string.recap_mid_body, long(saved), long(screen - p.goalMin), stoppedLine)

            else -> pick(R.array.recap_bad_titles) to
                t(R.string.recap_bad_body, long(screen), long(abs(saved)))
        }
    }

    private fun weekly(p: Profile.Data, stats: Map<Long, Map<String, Stats.Day>>, day: Long): Pair<String, String>? {
        val days = (0..6).map { day - it }.filter { screenMinutes(it) > 0 }
        if (days.isEmpty()) return null
        val total = days.sumOf { screenMinutes(it) }
        val saved = days.sumOf { p.baselineMin - screenMinutes(it) }
        val onGoal = days.count { screenMinutes(it) <= p.goalMin }
        val stopped = days.sumOf { d -> stats[d].orEmpty().filterKeys { it != Stats.SCREEN }.values.sumOf { it.stopped } }
        val avg = total.toDouble() / days.size
        val years = Profile.yearsBack(p, avg)

        return if (saved > 0) {
            pick(R.array.recap_week_good_titles) to t(
                R.string.recap_week_good,
                long(saved), activity(saved), onGoal, days.size, stopped, yearsText(years),
            )
        } else {
            pick(R.array.recap_week_bad_titles) to t(R.string.recap_week_bad, long(total), onGoal, days.size)
        }
    }

    private fun post(ctx: Context, title: String, text: String, weekly: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, t(R.string.recap_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = t(R.string.recap_channel_desc)
            }
        )
        val target = if (weekly) StatsActivity::class.java else MainActivity::class.java
        val open = PendingIntent.getActivity(
            ctx, 8, Intent(ctx, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(if (weekly) 2 else 1, n)
        } catch (e: SecurityException) {
            // notifications not allowed
        }
    }

    // ---------- words

    private fun pick(arrayId: Int): String = ta(arrayId).random()

    /** "45 minutes", "1 hour", "2 hours and 10 minutes" in the app's language */
    private fun long(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        val hs = tp(R.plurals.hours_n, h, h)
        val ms = tp(R.plurals.minutes_long, m, m)
        return when {
            h == 0 -> ms
            m == 0 -> hs
            else -> t(R.string.and_join, hs, ms)
        }
    }

    /** Something real you could do with that time. */
    private fun activity(minutes: Int): String = pick(
        when {
            minutes < 20 -> R.array.act_20
            minutes < 45 -> R.array.act_45
            minutes < 90 -> R.array.act_90
            minutes < 150 -> R.array.act_150
            minutes < 300 -> R.array.act_300
            minutes < 600 -> R.array.act_600
            else -> R.array.act_more
        }
    )
}

/** Fires the evening recap, and re-schedules after reboot/update. */
class RecapReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        if (intent.action == "dk.intention.app.RECAP") Recap.send(ctx)
        Recap.schedule(ctx)
    }
}
