package com.example.services

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.VisibleForTesting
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

/**
 * Handles Google Play one-time in-app product "aegis_fire_pro".
 * Entitlement callback receives:
 * - entitlementDecision = true  -> confirmed PURCHASED
 * - entitlementDecision = false -> queryPurchasesAsync returned OK with NO PURCHASED "aegis_fire_pro"
 * - entitlementDecision = null  -> inconclusive (cancel, network error, pending, billing not ready); preserves cached Pro=true
 */
class BillingManager(
    context: Context,
    private val onProductPriceLoaded: (priceLabel: String, isStoreReady: Boolean) -> Unit,
    private val onEntitlementUpdated: (entitlementDecision: Boolean?, isPending: Boolean, message: String?) -> Unit
) {
    companion object {
        const val PRODUCT_ID_AEGIS_PRO = "aegis_fire_pro"
        const val DEFAULT_PRICE_LABEL = ""

        @VisibleForTesting
        internal fun evaluateQueryPurchasesOutcome(
            responseCode: Int,
            hasPurchasedPro: Boolean,
            hasPendingPro: Boolean,
            notifyIfNotFound: Boolean
        ): Triple<Boolean?, Boolean, String?> {
            if (responseCode != BillingClient.BillingResponseCode.OK) {
                val msg = if (notifyIfNotFound) {
                    "Unable to verify purchases right now (Error $responseCode)."
                } else {
                    null
                }
                return Triple(null, false, msg)
            }
            return when {
                hasPurchasedPro -> {
                    val msg = if (notifyIfNotFound) {
                        "Aegis Pro unlocked! All ads removed and premium tools active."
                    } else {
                        null
                    }
                    Triple(true, false, msg)
                }
                hasPendingPro -> Triple(
                    null,
                    true,
                    if (notifyIfNotFound) "Purchase pending confirmation from Google Play." else null
                )
                else -> {
                    val msg = if (notifyIfNotFound) {
                        "No previous Aegis Pro purchase found on this Google account."
                    } else {
                        null
                    }
                    Triple(false, false, msg)
                }
            }
        }
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var proProductDetails: ProductDetails? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases != null) {
                    handlePurchases(purchases, notifySuccess = true, isAuthoritativeQuery = false)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                mainHandler.post {
                    onEntitlementUpdated(null, false, "Purchase canceled")
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryExistingPurchases(notifyIfNotFound = false)
            }
            else -> {
                Log.w("BillingManager", "Purchase failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                mainHandler.post {
                    onEntitlementUpdated(
                        null,
                        false,
                        "Play Billing unavailable (${billingResult.debugMessage.ifBlank { "Error ${billingResult.responseCode}" }})"
                    )
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProProductDetails()
            queryExistingPurchases(notifyIfNotFound = false)
            return
        }
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        queryProProductDetails()
                        queryExistingPurchases(notifyIfNotFound = false)
                    } else {
                        mainHandler.post {
                            onProductPriceLoaded(DEFAULT_PRICE_LABEL, false)
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    // Handled automatically by BillingClient.Builder.enableAutoServiceReconnection()
                }
            })
        } catch (e: Exception) {
            Log.w("BillingManager", "BillingClient init skipped: ${e.message}")
            mainHandler.post {
                onProductPriceLoaded(DEFAULT_PRICE_LABEL, false)
            }
        }
    }

    fun queryProProductDetails() {
        if (!billingClient.isReady) return
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT_ID_AEGIS_PRO)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            val productDetailsList = queryProductDetailsResult.productDetailsList
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val details = productDetailsList.first()
                proProductDetails = details
                val price = details.oneTimePurchaseOfferDetails?.formattedPrice ?: DEFAULT_PRICE_LABEL
                mainHandler.post {
                    onProductPriceLoaded(price, true)
                }
            } else {
                mainHandler.post {
                    onProductPriceLoaded(DEFAULT_PRICE_LABEL, false)
                }
            }
        }
    }

    fun queryExistingPurchases(notifyIfNotFound: Boolean = true) {
        if (!billingClient.isReady) {
            startConnection()
            if (notifyIfNotFound) {
                mainHandler.post {
                    onEntitlementUpdated(null, false, "Google Play Billing is not connected right now.")
                }
            }
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val matched = purchases.filter { it.products.contains(PRODUCT_ID_AEGIS_PRO) }
                if (matched.isNotEmpty()) {
                    handlePurchases(matched, notifySuccess = notifyIfNotFound, isAuthoritativeQuery = true)
                } else {
                    val outcome = evaluateQueryPurchasesOutcome(
                        responseCode = billingResult.responseCode,
                        hasPurchasedPro = false,
                        hasPendingPro = false,
                        notifyIfNotFound = notifyIfNotFound
                    )
                    mainHandler.post {
                        onEntitlementUpdated(outcome.first, outcome.second, outcome.third)
                    }
                }
            } else {
                val outcome = evaluateQueryPurchasesOutcome(
                    responseCode = billingResult.responseCode,
                    hasPurchasedPro = false,
                    hasPendingPro = false,
                    notifyIfNotFound = notifyIfNotFound
                )
                mainHandler.post {
                    onEntitlementUpdated(outcome.first, outcome.second, outcome.third)
                }
            }
        }
    }

    fun launchProPurchase(activity: Activity) {
        val details = proProductDetails
        if (!billingClient.isReady || details == null) {
            startConnection()
            mainHandler.post {
                onEntitlementUpdated(
                    null,
                    false,
                    "Google Play Store product '$PRODUCT_ID_AEGIS_PRO' could not be loaded right now. Check your connection and try again."
                )
            }
            return
        }
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    private fun handlePurchases(
        purchases: List<Purchase>,
        notifySuccess: Boolean,
        isAuthoritativeQuery: Boolean
    ) {
        var unlocked = false
        var pending = false

        purchases.forEach { purchase ->
            if (!purchase.products.contains(PRODUCT_ID_AEGIS_PRO)) return@forEach
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    unlocked = true
                    if (!purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        billingClient.acknowledgePurchase(ackParams) { ackResult ->
                            Log.d("BillingManager", "Acknowledge result: ${ackResult.responseCode}")
                        }
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    pending = true
                }
            }
        }

        val outcome = evaluateQueryPurchasesOutcome(
            responseCode = BillingClient.BillingResponseCode.OK,
            hasPurchasedPro = unlocked,
            hasPendingPro = pending,
            notifyIfNotFound = notifySuccess
        )

        val finalDecision = when {
            unlocked -> true
            isAuthoritativeQuery && !pending -> false
            else -> null
        }

        mainHandler.post {
            onEntitlementUpdated(finalDecision, outcome.second, outcome.third)
        }
    }

    fun destroy() {
        try {
            billingClient.endConnection()
        } catch (_: Exception) {
        }
    }
}
