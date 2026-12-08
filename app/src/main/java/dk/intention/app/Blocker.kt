package dk.intention.app

import android.content.Context
import java.util.Calendar

/**
 * The rules. Opening a tracked app uses one of its opens and allows it until the session
 * ends (or a block period starts). Outside a session the BlockerService covers the app.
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

    /**
     * Start of the current period. "Per døgn" follows the calendar day (resets at midnight);
     * shorter periods are rolling (e.g. the last 4 hours).
     */
    private fun windowStart(app: TrackedApp, now: Long): Long =
        if (app.windowHours >= 24) nextOccurrence(now, 0) - 24 * HOUR else now - app.windowHours * HOUR

    /** When the oldest open in the period stops counting. */
    private fun windowEnd(app: TrackedApp, now: Long, oldest: Long): Long =
        if (app.windowHours >= 24) nextOccurrence(now, 0) else oldest + app.windowHours * HOUR

    private fun recentOpens(state: AppState, app: TrackedApp, now: Long): List<Long> {
        val start = windowStart(app, now)
        return state.opens[app.pkg].orEmpty().filter { it >= start }
    }

    // ---------- rules ----------

    fun status(state: AppState, app: TrackedApp, now: Long): Status {
        if (activeBlock(state, now) != null) return Status.Blocked(blockEnd(state, now))
        state.sessions[app.pkg]?.let { end -> if (end > now) return Status.Active(end) }
        val recent = recentOpens(state, app, now)
        return if (recent.size < app.opensAllowed) {
            Status.Available(app.opensAllowed - recent.size, app.opensAllowed)
        } else {
            Status.Exhausted(windowEnd(app, now, recent.minOrNull() ?: now))
        }
    }

    /** Starts a session (uses one open). On [OpenResult.Ok] the caller launches the app. */
    fun open(ctx: Context, pkg: String): OpenResult {
        val now = System.currentTimeMillis()
        val state = Store.load(ctx)
        val app = state.apps.firstOrNull { it.pkg == pkg } ?: return OpenResult.Failed(t(R.string.unknown_app))

        when (status(state, app, now)) {
            is Status.Active -> return OpenResult.Ok
            is Status.Blocked -> return OpenResult.Blocked
            is Status.Exhausted -> return OpenResult.Exhausted
            is Status.Available -> Unit
        }

        val end = minOf(now + app.sessionMinutes * MIN, nextBlockStart(state, now) ?: Long.MAX_VALUE)
        Store.update(ctx) { s ->
            val history = s.opens[pkg].orEmpty().filter { it >= windowStart(app, now) } + now
            s.copy(opens = s.opens + (pkg to history), sessions = s.sessions + (pkg to end))
        }
        Stats.add(ctx, pkg, opens = 1)
        return OpenResult.Ok
    }
}
