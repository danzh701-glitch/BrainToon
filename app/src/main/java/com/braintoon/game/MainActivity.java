package com.braintoon.game;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import com.android.billingclient.api.*;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import java.util.*;
import org.json.JSONObject;

public class MainActivity extends Activity implements PurchasesUpdatedListener {
    private static final String[] IDS = {"lampu_15", "lampu_50", "lampu_150"};
    private final Map<String, ProductDetails> products = new HashMap<>();
    private WebView web;
    private BillingClient billing;
    private RewardedAd ad;
    private boolean loading, pageReady, tellResult;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFD99F6C);
        root.addView(web);
        root.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(root);
        billing = BillingClient.newBuilder(this).setListener(this)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection().build();
        billing.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult r) {
                if (r.getResponseCode() == BillingClient.BillingResponseCode.OK) { queryProducts(); restore(); }
            }
            @Override public void onBillingServiceDisconnected() { }
        });
        MobileAds.initialize(this, s -> runOnUiThread(this::loadAd));
        web.loadUrl("file:///android_asset/index.html");
    }

    private void js(String code) { runOnUiThread(() -> web.evaluateJavascript(code, null)); }
    private void toast(String text) { js("toast(" + JSONObject.quote(text) + ")"); }

    private void adMsg(String text) { js("adMsg(" + JSONObject.quote(text) + ")"); }

    private void loadAd() {
        if (loading || ad != null) return;
        loading = true;
        RewardedAd.load(this, BuildConfig.REWARDED_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override public void onAdLoaded(RewardedAd loaded) {
                ad = loaded; loading = false;
                if (tellResult) { tellResult = false; adMsg("Iklan sudah siap. Tekan tombol iklan sekali lagi."); }
            }
            @Override public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
                android.util.Log.w("BrainToonAds", "Gagal memuat: " + e.getCode() + " " + e.getMessage());
                if (tellResult) { tellResult = false; adMsg("Iklan gagal dimuat. Cek internet lalu coba lagi. Hadiah belum diberikan."); }
            }
        });
    }

    private void showRewarded() {
        if (ad == null) { tellResult = true; adMsg("Memuat iklan..."); loadAd(); return; }
        RewardedAd current = ad;
        ad = null;
        current.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { loadAd(); }
            @Override public void onAdFailedToShowFullScreenContent(AdError e) {
                adMsg("Iklan gagal ditampilkan, coba lagi. Hadiah belum diberikan.");
                loadAd();
            }
        });
        current.show(this, reward -> js("reward()"));
    }

    private void queryProducts() {
        List<QueryProductDetailsParams.Product> list = new ArrayList<>();
        for (String id : IDS) list.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id).setProductType(BillingClient.ProductType.INAPP).build());
        billing.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(list).build(),
                (r, result) -> runOnUiThread(() -> {
                    for (ProductDetails d : result.getProductDetailsList()) products.put(d.getProductId(), d);
                    sendPrices();
                }));
    }

    private void sendPrices() {
        if (!pageReady) return;
        for (ProductDetails d : products.values()) {
            if (d.getOneTimePurchaseOfferDetails() == null) continue;
            js("setPrice(" + JSONObject.quote(d.getProductId()) + ","
                    + JSONObject.quote(d.getOneTimePurchaseOfferDetails().getFormattedPrice()) + ")");
        }
    }

    private void restore() {
        if (!pageReady || !billing.isReady()) return;
        billing.queryPurchasesAsync(QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP).build(),
                (r, purchases) -> { for (Purchase p : purchases) deliver(p); });
    }

    private void deliver(Purchase p) {
        if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) return;
        for (String id : p.getProducts())
            js("purchased(" + JSONObject.quote(p.getPurchaseToken()) + "," + JSONObject.quote(id) + "," + p.getQuantity() + ")");
    }

    @Override public void onPurchasesUpdated(BillingResult r, List<Purchase> purchases) {
        int code = r.getResponseCode();
        if (code == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) deliver(p);
        } else if (code == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            restore();
        } else if (code != BillingClient.BillingResponseCode.USER_CANCELED) {
            toast("Pembelian gagal, coba lagi.");
        }
    }

    private class Bridge {
        @JavascriptInterface public void ready() { runOnUiThread(() -> { pageReady = true; sendPrices(); restore(); }); }
        @JavascriptInterface public void showAd() { runOnUiThread(MainActivity.this::showRewarded); }
        @JavascriptInterface public void buy(String id) {
            runOnUiThread(() -> {
                ProductDetails d = products.get(id);
                if (d == null) { toast("Produk belum tersedia."); queryProducts(); return; }
                billing.launchBillingFlow(MainActivity.this, BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(Collections.singletonList(
                                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build()))
                        .build());
            });
        }
        @JavascriptInterface public void consume(String token) {
            billing.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(token).build(), (r, t) -> { });
        }
    }

    // Tanpa pauseTimers(): itu juga menghentikan WebView milik iklan.
    @Override protected void onPause() { js("ac&&ac.suspend()"); web.onPause(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); js("ac&&ac.resume()"); restore(); }
    @Override protected void onDestroy() { billing.endConnection(); web.destroy(); super.onDestroy(); }
    @Override public void onBackPressed() {
        web.evaluateJavascript("back()", handled -> { if (!"true".equals(handled)) finish(); });
    }
}
