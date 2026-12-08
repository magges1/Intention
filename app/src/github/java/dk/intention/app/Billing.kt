package dk.intention.app

import android.app.Activity
import android.content.Context

/** The GitHub build has no payments. */
object Billing {
    var onPurchased: (() -> Unit)? = null

    @Suppress("UNUSED_PARAMETER")
    suspend fun refresh(ctx: Context): Boolean? = true

    @Suppress("UNUSED_PARAMETER")
    suspend fun plans(ctx: Context): List<Plan> = emptyList()

    @Suppress("UNUSED_PARAMETER")
    fun launch(activity: Activity, basePlanId: String): Boolean = false
}
