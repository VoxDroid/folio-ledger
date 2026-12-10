package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubscriptionPlanOffer(
    val productId: String,
    val title: String,
    val formattedPrice: String,
    val billingPeriodLabel: String,
    val offerToken: String?,
    val productDetails: ProductDetails?
)

data class BillingUiState(
    val isConnecting: Boolean = true,
    val isPlayBillingReady: Boolean = false,
    val isProActive: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val monthlyOffer: SubscriptionPlanOffer = SubscriptionPlanOffer(
        productId = PlayBillingManager.PRODUCT_PRO_MONTHLY,
        title = "Folio Pro Monthly",
        formattedPrice = "$9.99 / mo",
        billingPeriodLabel = "Billed monthly",
        offerToken = null,
        productDetails = null
    ),
    val annualOffer: SubscriptionPlanOffer = SubscriptionPlanOffer(
        productId = PlayBillingManager.PRODUCT_PRO_ANNUAL,
        title = "Folio Pro Annual",
        formattedPrice = "$79.99 / yr",
        billingPeriodLabel = "Save 33% • Billed yearly",
        offerToken = null,
        productDetails = null
    ),
    val statusNote: String? = null
)

interface BillingGateway {
    val billingState: StateFlow<BillingUiState>
    fun launchSubscriptionFlow(activity: Activity, offer: SubscriptionPlanOffer)
    fun refreshPurchases()
    fun clearStatusNote()
    fun release()
}

class PlayBillingManager(context: Context) : PurchasesUpdatedListener, BillingGateway {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _billingState = MutableStateFlow(BillingUiState())
    override val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        connectAndSync()
    }

    fun connectAndSync() {
        if (billingClient.isReady) {
            querySubscriptions()
            queryActivePurchases()
            return
        }
        _billingState.update { it.copy(isConnecting = true) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    _billingState.update {
                        it.copy(
                            isConnecting = false,
                            isPlayBillingReady = true,
                            statusNote = null
                        )
                    }
                    querySubscriptions()
                    queryActivePurchases()
                } else {
                    Log.w(TAG, "Play Billing setup unavailable: ${billingResult.debugMessage}")
                    _billingState.update {
                        it.copy(
                            isConnecting = false,
                            isPlayBillingReady = false,
                            statusNote = "Google Play Billing unavailable in this environment (${billingResult.responseCode}). Configure products in Play Console to test live checkout."
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingState.update { it.copy(isConnecting = false) }
            }
        })
    }

    override fun refreshPurchases() {
        if (billingClient.isReady) {
            queryActivePurchases()
            querySubscriptions()
        } else {
            connectAndSync()
        }
    }

    private fun querySubscriptions() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_PRO_MONTHLY)
                .setProductType(ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_PRO_ANNUAL)
                .setProductType(ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode != BillingResponseCode.OK) {
                Log.w(TAG, "Product details query failed: ${billingResult.debugMessage}")
                return@queryProductDetailsAsync
            }

            val detailsList = result.productDetailsList
            val monthly = detailsList.firstOrNull { it.productId == PRODUCT_PRO_MONTHLY }
            val annual = detailsList.firstOrNull { it.productId == PRODUCT_PRO_ANNUAL }

            _billingState.update { state ->
                state.copy(
                    monthlyOffer = monthly?.let { mapToOffer(it, "Billed monthly") } ?: state.monthlyOffer,
                    annualOffer = annual?.let { mapToOffer(it, "Save 33% • Billed yearly") } ?: state.annualOffer,
                    statusNote = if (detailsList.isEmpty()) {
                        "Play Console products ($PRODUCT_PRO_MONTHLY, $PRODUCT_PRO_ANNUAL) are not yet published for this package."
                    } else {
                        null
                    }
                )
            }
        }
    }

    private fun mapToOffer(details: ProductDetails, fallbackPeriod: String): SubscriptionPlanOffer {
        val firstOffer = details.subscriptionOfferDetails?.firstOrNull()
        val firstPhase = firstOffer?.pricingPhases?.pricingPhaseList?.firstOrNull()
        return SubscriptionPlanOffer(
            productId = details.productId,
            title = details.name.ifBlank { details.title },
            formattedPrice = firstPhase?.formattedPrice ?: "$9.99",
            billingPeriodLabel = fallbackPeriod,
            offerToken = firstOffer?.offerToken,
            productDetails = details
        )
    }

    private fun queryActivePurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingResponseCode.OK) {
                handlePurchases(purchases)
            } else {
                Log.w(TAG, "Query purchases failed: ${billingResult.debugMessage}")
            }
        }
    }

    override fun launchSubscriptionFlow(activity: Activity, offer: SubscriptionPlanOffer) {
        val details = offer.productDetails
        val token = offer.offerToken
        if (!billingClient.isReady || details == null || token.isNullOrBlank()) {
            _billingState.update {
                it.copy(
                    statusNote = "Live checkout requires publishing '${offer.productId}' in Google Play Console and signing in on a licensed Play Store device."
                )
            }
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(token)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingResponseCode.OK) {
            _billingState.update {
                it.copy(statusNote = "Unable to open Google Play checkout: ${result.debugMessage}")
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    handlePurchases(purchases)
                }
            }
            BillingResponseCode.USER_CANCELED -> {
                _billingState.update { it.copy(statusNote = "Subscription checkout cancelled.") }
            }
            else -> {
                _billingState.update {
                    it.copy(statusNote = "Billing update (${billingResult.responseCode}): ${billingResult.debugMessage}")
                }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var proGranted = false
        var pendingFound = false

        for (purchase in purchases) {
            val matchesPro = purchase.products.any {
                it == PRODUCT_PRO_MONTHLY || it == PRODUCT_PRO_ANNUAL
            }
            if (!matchesPro) continue

            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    proGranted = true
                    if (!purchase.isAcknowledged) {
                        acknowledgePurchase(purchase)
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    pendingFound = true
                }
                else -> Unit
            }
        }

        _billingState.update {
            it.copy(
                isProActive = proGranted,
                hasPendingPurchase = pendingFound,
                statusNote = when {
                    proGranted -> "Folio Pro subscription active."
                    pendingFound -> "Subscription payment is pending confirmation."
                    else -> it.statusNote
                }
            )
        }
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        scope.launch {
            billingClient.acknowledgePurchase(params) { result ->
                if (result.responseCode != BillingResponseCode.OK) {
                    Log.e(TAG, "Failed to acknowledge purchase: ${result.debugMessage}")
                }
            }
        }
    }

    override fun clearStatusNote() {
        _billingState.update { it.copy(statusNote = null) }
    }

    override fun release() {
        scope.cancel()
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        private const val TAG = "PlayBilling"
        const val PRODUCT_PRO_MONTHLY = "folio_pro_monthly"
        const val PRODUCT_PRO_ANNUAL = "folio_pro_annual"
    }
}
