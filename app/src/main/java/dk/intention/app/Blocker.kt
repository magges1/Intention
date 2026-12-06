package dk.intention.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * The rules. Model: every tracked app is suspended by default. Opening one through Intention
 * uses up one of its opens and unsuspends it until the session ends (or a block period starts).
 */
object Blocker {
    private const val MIN = 60_000L
    private const val HOUR = 60 * MIN

    sealed class Status {
        data class Active(val until: Long) : Status()
        data class Blocked(val until: Long) : Status()
        data class Available(val left: Int, val total: Int) : Status()
        data class Exhausted(val nextAt: Long) : Status()
    }

    sealed class OpenResult {
        object Ok : OpenResult()
        object NoShizuku : OpenResult()
        object Blocked : OpenResult()
        object Exhausted : OpenResult()
        data class Failed(val message: String) : OpenResult()
    }

    // ---------- time helpers ----------

    fun minuteOfDay(t: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun nextOccurrence(from: Long, minuteOfDay: Int): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= from) c.add(Calendar.DAY_OF_MONTH, 1)
        return c.timeInMillis
    }

    fun activeBlock(state: AppState, now: Long): BlockWindow? {
        val m = minuteOfDay(now)
        return state.blocks.firstOrNull { it.contains(m) }
    }

    /** End of the current (possibly overlapping) block periods. */
    private fun blockEnd(state: AppState, now: Long): Long {
        var t = now
        repeat(state.blocks.size + 1) {
            val b = activeBlock(state, t) ?: return t
            t = nextOccurrence(t, b.endMin)
        }
        return t
    }

    private fun nextBlockStart(state: AppState, now: Long): Long? =
        state.blocks.minOfOrNull { nextOccurrence(now, it.startMin) }

    private fun recentOpens(state: AppState, app: TrackedApp, now: Long): List<Long> =
        state.opens[app.pkg].orEmpty().filter { it > now - app.windowHours * HOUR }

    // ---------- rules ----------

    fun status(state: AppState, app: TrackedApp, now: Long): Status {
        if (activeBlock(state, now) != null) return Status.Blocked(blockEnd(state, now))
        state.sessions[app.pkg]?.let { end -> if (end > now) return Status.Active(end) }
        val recent = recentOpens(state, app, now)
        return if (recent.size < app.opensAllowed) {
            Status.Available(app.opensAllowed - recent.size, app.opensAllowed)
        } else {
            Status.Exhausted((recent.minOrNull() ?: now) + app.windowHours * HOUR)
        }
    }

    /** Call from a background thread. On [OpenResult.Ok] the caller launches the app. */
    fun open(ctx: Context, pkg: String): OpenResult {
        if (!Sh.ready()) return OpenResult.NoShizuku
        val now = System.currentTimeMillis()
        val state = Store.load(ctx)
        val app = state.apps.firstOrNull { it.pkg == pkg } ?: return OpenResult.Failed("Ukendt app")

        when (status(state, app, now)) {
            is Status.Active -> {
                return if (Sh.setSuspended(pkg, false)) OpenResult.Ok else OpenResult.Failed("Kunne ikke frigive appen")
            }
            is Status.Blocked -> return OpenResult.Blocked
            is Status.Exhausted -> return OpenResult.Exhausted
            is Status.Available -> Unit
        }

        val end = minOf(now + app.sessionMinutes * MIN, nextBlockStart(state, now) ?: Long.MAX_VALUE)
        if (!Sh.setSuspended(pkg, false)) return OpenResult.Failed("Kunne ikke frigive appen")

        Store.update(ctx) { s ->
            val history = s.opens[pkg].orEmpty().filter { it > now - app.windowHours * HOUR } + now
            s.copy(opens = s.opens + (pkg to history), sessions = s.sessions + (pkg to end))
        }
        scheduleNext(ctx)
        return OpenResult.Ok
    }

    /** Brings every tracked app in line with the rules. Call from a background thread. */
    fun reconcile(ctx: Context) {
        val now = System.currentTimeMillis()
        val state = Store.load(ctx)
        if (!Sh.ready()) {
            // Can't re-suspend without Shizuku: try again in a minute while sessions are open.
            if (state.sessions.isNotEmpty()) scheduleAt(ctx, now + MIN)
            return
        }
        val blocked = activeBlock(state, now) != null
        val ended = mutableSetOf<String>()
        for (app in state.apps) {
            val end = state.sessions[app.pkg]
            val allowed = !blocked && end != null && end > now
            Sh.setSuspended(app.pkg, !allowed)
            if (!allowed) ended += app.pkg
        }
        ended += state.sessions.keys.filter { k -> state.apps.none { it.pkg == k } }
        Store.update(ctx) { s -> s.copy(sessions = s.sessions - ended) }
        scheduleNext(ctx)
    }

    // ---------- alarms ----------

    private fun alarmIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        1,
        Intent(ctx, ReconcileReceiver::class.java).setAction("dk.intention.app.RECONCILE"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun scheduleNext(ctx: Context) {
        val next = Store.load(ctx).sessions.values.minOrNull()
        if (next == null) {
            ctx.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(ctx))
        } else {
            scheduleAt(ctx, next + 1_000)
        }
    }

    private fun scheduleAt(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(ctx)
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (exactAllowed) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}

/** Fires when a session ends, and after reboot. */
class ReconcileReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Sh.awaitBinder(5_000)
                Blocker.reconcile(app)
            } finally {
                pending.finish()
            }
        }
    }
}
