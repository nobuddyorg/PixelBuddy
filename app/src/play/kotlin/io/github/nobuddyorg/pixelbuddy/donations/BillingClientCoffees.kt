package io.github.nobuddyorg.pixelbuddy.donations

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** [CoffeeBilling] through Google Play Billing Library 9. Everything runs on the main thread, as the library wants. */
internal class BillingClientCoffees(
    context: Context,
    onUpdate: (PurchaseUpdate) -> Unit,
) : CoffeeBilling {
    private val client =
        BillingClient
            .newBuilder(context)
            .setListener { result, purchases ->
                onUpdate(
                    when (result.responseCode) {
                        BillingResponseCode.OK -> PurchaseUpdate.Bought(purchases.orEmpty().map { it.toCoffee() })
                        BillingResponseCode.USER_CANCELED -> PurchaseUpdate.Canceled
                        BillingResponseCode.ITEM_ALREADY_OWNED -> PurchaseUpdate.AlreadyOwned
                        else -> PurchaseUpdate.Failed
                    },
                )
            }.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            // Reconnects by itself before a call when Google Play dropped the connection.
            .enableAutoServiceReconnection()
            .build()

    /** The products from the last [coffees], for the purchase screen. */
    private var products = emptyMap<String, ProductDetails>()

    override suspend fun connect(): Boolean =
        client.isReady ||
            suspendCancellableCoroutine { continuation ->
                client.startConnection(
                    object : BillingClientStateListener {
                        override fun onBillingSetupFinished(result: BillingResult) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    result.responseCode == BillingResponseCode.OK,
                                )
                            }
                        }

                        override fun onBillingServiceDisconnected() {
                            if (continuation.isActive) continuation.resume(false)
                        }
                    },
                )
            }

    override suspend fun coffees(ids: List<String>): List<Coffee>? {
        val params =
            QueryProductDetailsParams
                .newBuilder()
                .setProductList(
                    ids.map {
                        QueryProductDetailsParams.Product
                            .newBuilder()
                            .setProductId(it)
                            .setProductType(ProductType.INAPP)
                            .build()
                    },
                ).build()
        val result = client.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingResponseCode.OK) return null
        val offers =
            result.productDetailsList.orEmpty().mapNotNull { product ->
                product.offer()?.let { product to it }
            }
        products = offers.associate { (product, _) -> product.productId to product }
        return offers.map { (product, offer) -> Coffee(product.productId, product.name, offer.formattedPrice) }
    }

    override suspend fun unconsumed(): List<CoffeePurchase>? {
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
        val result = client.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingResponseCode.OK) return null
        return result.purchasesList.map { it.toCoffee() }
    }

    override suspend fun consume(purchase: CoffeePurchase): Boolean {
        val params = ConsumeParams.newBuilder().setPurchaseToken(purchase.token).build()
        return client.consumePurchase(params).billingResult.responseCode == BillingResponseCode.OK
    }

    override fun launch(
        activity: Activity,
        coffee: Coffee,
    ): Launch {
        val product = products[coffee.id] ?: return Launch.Failed
        val offerToken = product.offer()?.offerToken ?: return Launch.Failed
        val params =
            BillingFlowParams
                .newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams
                            .newBuilder()
                            .setProductDetails(product)
                            .setOfferToken(offerToken)
                            .build(),
                    ),
                ).build()
        return when (client.launchBillingFlow(activity, params).responseCode) {
            BillingResponseCode.OK -> Launch.Shown
            BillingResponseCode.ITEM_ALREADY_OWNED -> Launch.AlreadyOwned
            else -> Launch.Failed
        }
    }

    override fun close() = client.endConnection()

    private fun ProductDetails.offer() = oneTimePurchaseOfferDetailsList?.firstOrNull()

    private fun Purchase.toCoffee() =
        CoffeePurchase(token = purchaseToken, pending = purchaseState != Purchase.PurchaseState.PURCHASED)
}
