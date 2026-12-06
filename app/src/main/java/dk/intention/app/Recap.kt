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

    fun send(ctx: Context) {
        val prefs = ctx.getSharedPreferences("recap", Context.MODE_PRIVATE)
        val t = today()
        if (prefs.getLong("lastDay", 0) == t) return
        val profile = Profile.load(ctx) ?: return
        val stats = Stats.load(ctx)
        screenCache = ScreenTime.minutesByDay(ctx, (0..6).map { t - it })

        val message = if (LocalDate.ofEpochDay(t).dayOfWeek == DayOfWeek.SUNDAY) {
            weekly(ctx, profile, stats, t)
        } else {
            daily(ctx, profile, stats, t)
        } ?: return

        post(ctx, message.first, message.second, weekly = LocalDate.ofEpochDay(t).dayOfWeek == DayOfWeek.SUNDAY)
        prefs.edit().putLong("lastDay", t).apply()
    }

    private var screenCache: Map<Long, Int> = emptyMap()

    @Suppress("UNUSED_PARAMETER")
    private fun screenMinutes(stats: Map<Long, Map<String, Stats.Day>>, day: Long): Int = screenCache[day] ?: 0

    private fun daily(ctx: Context, p: Profile.Data, stats: Map<Long, Map<String, Stats.Day>>, t: Long): Pair<String, String>? {
        val screen = screenMinutes(stats, t)
        if (screen == 0) return null // nothing measured (blocking was off)
        val saved = p.baselineMin - screen
        val stopped = stats[t].orEmpty().filterKeys { it != Stats.SCREEN }.values.sumOf { it.stopped }
        val streak = Store.load(ctx).apps.maxOfOrNull { it.streak() } ?: 0
        val streakLine = if (streak >= 2) " 🔥 $streak dage i træk." else ""
        val stoppedLine = if (stopped > 0) " Du stoppede dig selv $stopped ${if (stopped == 1) "gang" else "gange"}." else ""

        return when {
            screen <= p.goalMin -> pick(
                "Godt gået! 🎉", "Sådan! 💪", "Du vandt dagen 🏆", "Stærkt gået ✨",
            ) to "I dag fik du ${long(saved)} tilbage – nok til ${activity(saved)}. Du ramte dit mål.$stoppedLine$streakLine"

            saved > 0 -> pick(
                "På rette vej 👣", "Det går fremad 📈", "Godt skridt 👏",
            ) to "Du fik ${long(saved)} tilbage i forhold til før. Du var ${long(screen - p.goalMin)} fra dit mål – det tager vi i morgen.$stoppedLine"

            else -> pick(
                "Vi tager den i morgen 🌅", "I morgen er en ny dag 🌱", "Ingen skam i det 🤝",
            ) to "${long(screen)} skærmtid i dag – ${long(abs(saved))} over din gamle vane. Læg telefonen væk, og prøv igen i morgen. Du kan godt."
        }
    }

    private fun weekly(ctx: Context, p: Profile.Data, stats: Map<Long, Map<String, Stats.Day>>, t: Long): Pair<String, String>? {
        val days = (0..6).map { t - it }.filter { screenMinutes(stats, it) > 0 }
        if (days.isEmpty()) return null
        val total = days.sumOf { screenMinutes(stats, it) }
        val saved = days.sumOf { p.baselineMin - screenMinutes(stats, it) }
        val onGoal = days.count { screenMinutes(stats, it) <= p.goalMin }
        val stopped = days.sumOf { d -> stats[d].orEmpty().filterKeys { it != Stats.SCREEN }.values.sumOf { it.stopped } }
        val avg = total.toDouble() / days.size
        val years = Profile.yearsBack(p, avg)

        return if (saved > 0) {
            pick("Ugen der gik 🏆", "Sikke en uge 🙌", "Ugens resultat 🎯") to
                "Du fik ${long(saved)} tilbage i denne uge – nok til ${activity(saved)}. " +
                "$onGoal af ${days.size} dage under målet, og du stoppede dig selv $stopped gange. " +
                "Holder du det, får du ${yearsText(years)} af dit liv tilbage."
        } else {
            pick("Ugen der gik 📊", "Ny uge, ny chance 🌱") to
                "${long(total)} skærmtid i denne uge – lidt over din gamle vane. " +
                "$onGoal af ${days.size} dage ramte du målet. Ny uge i morgen – vi tager den! 💪"
        }
    }

    private fun post(ctx: Context, title: String, text: String, weekly: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Daglig opgørelse", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Hver aften: hvor meget tid du fik tilbage"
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

    private fun pick(vararg options: String): String = options.random()

    /** "45 minutter", "1 time", "2 timer og 10 minutter" */
    private fun long(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        val hs = if (h == 1) "1 time" else "$h timer"
        val ms = if (m == 1) "1 minut" else "$m minutter"
        return when {
            h == 0 -> ms
            m == 0 -> hs
            else -> "$hs og $ms"
        }
    }

    /** Something real you could do with that time. */
    private fun activity(minutes: Int): String = when {
        minutes < 20 -> "en kop kaffe i ro og mag"
        minutes < 45 -> pick("en gåtur", "et kapitel i en god bog", "et langt opkald til en ven")
        minutes < 90 -> pick("en løbetur og et bad", "at lave aftensmad fra bunden", "en træningstime")
        minutes < 150 -> pick("en hel film", "en lang middag", "en tur i skoven")
        minutes < 300 -> pick("en hel eftermiddag med familien", "en god bog fra start til slut")
        minutes < 600 -> "en hel arbejdsdag"
        else -> pick("en weekendtur", "at lære noget helt nyt")
    }
}

/** Fires the evening recap, and re-schedules after reboot/update. */
class RecapReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        if (intent.action == "dk.intention.app.RECAP") Recap.send(ctx)
        Recap.schedule(ctx)
    }
}
