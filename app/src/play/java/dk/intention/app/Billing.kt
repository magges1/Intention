package dk.intention.app

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Google Play Billing for the "intention_premium" subscription.
 * Play Console: one subscription with base plans "monthly" and "yearly",
 * each with a 7-day free-trial offer for new customers.
 */
object Billing {
    private const val PRODUCT = "intention_premium"
    private const val OK = BillingClient.BillingResponseCode.OK

    private var client: BillingClient? = null
    private var details: ProductDetails? = null
    private var appCtx: Context? = null

    /** Called on the main thread after a successful purchase. */
    var onPurchased: (() -> Unit)? = null

    private val listener = PurchasesUpdatedListener { result, purchases ->
        val ctx = appCtx ?: return@PurchasesUpdatedListener
        if (result.responseCode == OK && purchases != null) {
            CoroutineScope(Dispatchers.IO).launch {
                if (handle(ctx, purchases)) withContext(Dispatchers.Main) { onPurchased?.invoke() }
            }
        }
    }

    private suspend fun ready(ctx: Context): BillingClient? {
        appCtx = ctx.applicationContext
        val c = client ?: BillingClient.newBuilder(ctx.applicationContext)
            .setListener(listener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
            .also { client = it }
        if (c.isReady) return c
        val connected = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<Boolean> { cont ->
                c.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(r: BillingResult) {
                        if (cont.isActive) cont.resume(r.responseCode == OK)
                    }

                    override fun onBillingServiceDisconnected() {
                        if (cont.isActive) cont.resume(false)
                    }
                })
            }
        } ?: false
        return if (connected) c else null
    }

    /** Acknowledges new purchases; true if any subscription is active. */
    private suspend fun handle(ctx: Context, purchases: List<Purchase>): Boolean {
        val c = ready(ctx) ?: return false
        var active = false
        for (p in purchases) {
            if (p.purchaseState == Purchase.PurchaseState.PURCHASED) {
                active = true
                if (!p.isAcknowledged) {
                    c.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
                }
            }
        }
        if (active) Premium.set(ctx, true)
        return active
    }

    /** Checks the subscription with Google Play. Null if Play couldn't be reached (keep the cached state). */
    suspend fun refresh(ctx: Context): Boolean? {
        val c = ready(ctx) ?: return null
        val r = c.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        )
        if (r.billingResult.responseCode != OK) return null
        val active = handle(ctx, r.purchasesList)
        Premium.set(ctx, active)
        return active
    }

    private fun trialOffer(offers: List<ProductDetails.SubscriptionOfferDetails>) =
        offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }

    /** The plans to show, with the local price after the trial. */
    suspend fun plans(ctx: Context): List<Plan> {
        val c = ready(ctx) ?: return emptyList()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()
        // Billing 8: the callback returns a QueryProductDetailsResult (unfetched products are reported separately).
        val list = suspendCancellableCoroutine<List<ProductDetails>> { cont ->
            c.queryProductDetailsAsync(params) { r, result ->
                if (cont.isActive) cont.resume(if (r.responseCode == OK) result.productDetailsList else emptyList())
            }
        }
        val d = list.firstOrNull() ?: return emptyList()
        details = d
        return d.subscriptionOfferDetails.orEmpty().groupBy { it.basePlanId }.map { (base, offers) ->
            val trial = trialOffer(offers)
            val chosen = trial ?: offers.first()
            Plan(base, chosen.pricingPhases.pricingPhaseList.last().formattedPrice, trial != null)
        }
    }

    /** Opens Google Play's purchase sheet for the chosen plan (with the free trial when available). */
    fun launch(activity: Activity, basePlanId: String): Boolean {
        val c = client ?: return false
        val d = details ?: return false
        val offers = d.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == basePlanId }
        val offer = trialOffer(offers) ?: offers.firstOrNull() ?: return false
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(d)
                        .setOfferToken(offer.offerToken)
                        .build()
                )
            )
            .build()
        return c.launchBillingFlow(activity, params).responseCode == OK
    }
}
