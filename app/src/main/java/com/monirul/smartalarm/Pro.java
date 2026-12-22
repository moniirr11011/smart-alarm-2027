package com.monirul.smartalarm;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Smart Alarm Pro through Google Play. Prices always come from Play, never from the app. */
final class Pro {
    static final String YEARLY = "pro_yearly", MONTHLY = "pro_monthly", LIFETIME = "pro_lifetime";

    private final Context c; private final Runnable changed; private final BillingClient bc;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, ProductDetails> products = new HashMap<>();

    Pro(Context c, Runnable changed) {
        this.c = c.getApplicationContext(); this.changed = changed;
        bc = BillingClient.newBuilder(this.c).setListener((r, list) -> { if (r.getResponseCode() == BillingClient.BillingResponseCode.OK && list != null) { for (Purchase p : list) if (owned(p)) grant(true); } })
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).enableAutoServiceReconnection().build();
        bc.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult r) { if (r.getResponseCode() == BillingClient.BillingResponseCode.OK) { load(BillingClient.ProductType.SUBS, YEARLY, MONTHLY); load(BillingClient.ProductType.INAPP, LIFETIME); refresh(); } }
            @Override public void onBillingServiceDisconnected() { }
        });
    }

    private void load(String type, String... ids) {
        List<QueryProductDetailsParams.Product> l = new ArrayList<>();
        for (String id : ids) l.add(QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(type).build());
        bc.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(l).build(), (r, res) -> ui.post(() -> { for (ProductDetails d : res.getProductDetailsList()) products.put(d.getProductId(), d); changed.run(); }));
    }

    /** Pro is switched off only when Play has answered for both kinds and neither shows a purchase. */
    void refresh() {
        if (!bc.isReady()) return;
        bc.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(), (r1, subs) ->
                bc.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(), (r2, once) -> {
                    boolean own = false;
                    for (Purchase p : subs) own |= owned(p);
                    for (Purchase p : once) own |= owned(p);
                    boolean sure = r1.getResponseCode() == BillingClient.BillingResponseCode.OK && r2.getResponseCode() == BillingClient.BillingResponseCode.OK;
                    if (own || sure) grant(own);
                }));
    }

    private boolean owned(Purchase p) {
        if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) return false;
        if (!p.isAcknowledged()) bc.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), r -> { });
        return true;
    }
    private void grant(boolean v) { ui.post(() -> { Store s = new Store(c); if (s.flag("pro", false) != v) { s.set("pro", v); changed.run(); } }); }

    /** The offer Play gives this person: the free-trial one if they can have it, otherwise the plain plan. */
    private static ProductDetails.SubscriptionOfferDetails offer(ProductDetails d) {
        List<ProductDetails.SubscriptionOfferDetails> l = d.getSubscriptionOfferDetails();
        if (l == null || l.isEmpty()) return null;
        for (ProductDetails.SubscriptionOfferDetails o : l) if (o.getPricingPhases().getPricingPhaseList().get(0).getPriceAmountMicros() == 0) return o;
        return l.get(0);
    }
    boolean trial(String id) {
        ProductDetails d = products.get(id); ProductDetails.SubscriptionOfferDetails o = d == null ? null : offer(d);
        return o != null && o.getPricingPhases().getPricingPhaseList().get(0).getPriceAmountMicros() == 0;
    }
    /** Price text from Play, or null while it is not available. */
    String price(String id) {
        ProductDetails d = products.get(id);
        if (d == null) return null;
        ProductDetails.OneTimePurchaseOfferDetails one = d.getOneTimePurchaseOfferDetails();
        if (one != null) return one.getFormattedPrice();
        ProductDetails.SubscriptionOfferDetails o = offer(d);
        if (o == null) return null;
        List<ProductDetails.PricingPhase> ph = o.getPricingPhases().getPricingPhaseList();
        return ph.get(ph.size() - 1).getFormattedPrice();
    }

    boolean buy(Activity a, String id) {
        ProductDetails d = products.get(id);
        if (d == null) return false;
        BillingFlowParams.ProductDetailsParams.Builder b = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d);
        ProductDetails.SubscriptionOfferDetails o = offer(d);
        if (o != null) b.setOfferToken(o.getOfferToken());
        return bc.launchBillingFlow(a, BillingFlowParams.newBuilder().setProductDetailsParamsList(Collections.singletonList(b.build())).build()).getResponseCode() == BillingClient.BillingResponseCode.OK;
    }
    void close() { bc.endConnection(); }
}
