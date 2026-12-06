package dk.intention.app

import android.content.Context
import java.util.Locale
import kotlin.math.roundToInt

/** The intro answers, and the "years of your life" maths. */
object Profile {
    /** Average Danish life expectancy, rounded. */
    const val LIFE_EXPECTANCY = 81
    private const val AWAKE_HOURS = 16.0

    data class Data(val age: Int, val baselineMin: Int, val goalMin: Int, val startDay: Long)

    private const val PREFS = "profile"

    fun load(ctx: Context): Data? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.getBoolean("done", false)) return null
        return Data(
            age = p.getInt("age", 30),
            baselineMin = p.getInt("baseline", 240),
            goalMin = p.getInt("goal", 120),
            startDay = p.getLong("start", today()),
        )
    }

    fun save(ctx: Context, d: Data) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("done", true)
            .putInt("age", d.age)
            .putInt("baseline", d.baselineMin)
            .putInt("goal", d.goalMin)
            .putLong("start", d.startDay)
            .apply()
    }

    fun remainingYears(age: Int): Int = (LIFE_EXPECTANCY - age).coerceAtLeast(1)

    /** Years of the rest of your life spent on the screen at [minPerDay]. */
    fun yearsOnScreen(age: Int, minPerDay: Double): Double = remainingYears(age) * minPerDay / (24.0 * 60)

    fun percentOfAwake(minPerDay: Double): Int = (minPerDay / (AWAKE_HOURS * 60) * 100).roundToInt()

    /** Years back compared with the old habit, at [minPerDay]. */
    fun yearsBack(d: Data, minPerDay: Double): Double =
        yearsOnScreen(d.age, d.baselineMin.toDouble()) - yearsOnScreen(d.age, minPerDay)

    /** Average measured screen minutes per day over the last full days (since the intro), or null. */
    fun averageMinutes(ctx: Context, d: Data): Double? {
        val stats = Stats.load(ctx)
        val t = today()
        val days = (1..7).map { t - it }
            .filter { it >= d.startDay }
            .map { stats[it]?.get(Stats.SCREEN)?.seconds ?: 0 }
            .filter { it > 0 }
        return if (days.isEmpty()) null else days.average() / 60
    }

    /** One line for the dashboard about the years you're getting back. */
    fun lifeLine(ctx: Context, d: Data): String {
        val avg = averageMinutes(ctx, d)
        return if (avg == null) {
            "Rammer du dit mål, får du ${yearsText(yearsBack(d, d.goalMin.toDouble()))} af dit liv tilbage"
        } else {
            val back = yearsBack(d, avg)
            if (back > 0.05) "På din nuværende kurs får du ${yearsText(back)} af dit liv tilbage"
            else "Du ligger på niveau med din gamle vane – dit mål giver ${yearsText(yearsBack(d, d.goalMin.toDouble()))} tilbage"
        }
    }
}

private val da = Locale("da")

internal fun yearsText(years: Double): String = when {
    years >= 1 -> String.format(da, "%.1f år", years)
    years * 12 >= 1 -> "${(years * 12).roundToInt()} måneder"
    else -> "${(years * 365).roundToInt()} dage"
}

/** "2 t 10 m" / "45 m" */
internal fun shortDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes m"
    minutes % 60 == 0 -> "${minutes / 60} t"
    else -> "${minutes / 60} t ${minutes % 60} m"
}
