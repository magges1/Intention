package dk.intention.app

import android.content.Context

/** A subscription plan as shown on the paywall (from Google Play). */
data class Plan(val basePlanId: String, val price: String, val hasTrial: Boolean)

/**
 * Whether the user may use Intention. Only the Google Play build with the paywall switched on
 * requires a subscription (7-day free trial, then monthly or yearly).
 */
object Premium {
    val required: Boolean get() = BuildConfig.PAYWALL

    fun isActive(ctx: Context): Boolean =
        !required || ctx.getSharedPreferences("premium", Context.MODE_PRIVATE).getBoolean("active", false)

    fun set(ctx: Context, active: Boolean) {
        ctx.getSharedPreferences("premium", Context.MODE_PRIVATE).edit().putBoolean("active", active).apply()
    }
}
