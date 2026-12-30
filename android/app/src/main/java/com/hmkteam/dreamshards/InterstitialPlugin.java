package com.hmkteam.dreamshards;

import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.Window;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.applovin.mediation.MaxAd;
import com.applovin.mediation.MaxAdListener;
import com.applovin.mediation.MaxError;
import com.applovin.mediation.ads.MaxInterstitialAd;
import com.applovin.sdk.AppLovinMediationProvider;
import com.applovin.sdk.AppLovinSdk;
import com.applovin.sdk.AppLovinSdkInitializationConfiguration;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "Interstitial")
public class InterstitialPlugin extends Plugin implements MaxAdListener {
    private static final boolean CONFIGURED = !BuildConfig.MAX_SDK_KEY.trim().isEmpty()
            && !BuildConfig.MAX_INTERSTITIAL_ID.trim().isEmpty();
    private final Handler main = new Handler(Looper.getMainLooper());
    private MaxInterstitialAd ad;
    private PluginCall pending;
    private Dialog preview;
    private boolean destroyed;
    private int retries;

    @Override public void load() {
        if (!CONFIGURED) return;
        try {
            AppLovinSdkInitializationConfiguration config =
                    AppLovinSdkInitializationConfiguration.builder(BuildConfig.MAX_SDK_KEY)
                            .setMediationProvider(AppLovinMediationProvider.MAX).build();
            AppLovinSdk.getInstance(getContext()).initialize(config, sdk -> main.post(() -> {
                if (destroyed) return;
                ad = new MaxInterstitialAd(BuildConfig.MAX_INTERSTITIAL_ID, getContext());
                ad.setListener(this);
                preload();
            }));
        } catch (RuntimeException error) {
            Log.w("Interstitial", "MAX initialization failed", error);
        }
    }

    private void preload() {
        if (destroyed || ad == null) return;
        try {
            ad.loadAd();
        } catch (RuntimeException error) {
            scheduleRetry();
        }
    }

    private void scheduleRetry() {
        if (destroyed) return;
        retries = Math.min(6, retries + 1);
        main.postDelayed(this::preload, 1000L << retries);
    }

    @PluginMethod public void ready(PluginCall call) {
        main.post(() -> {
            boolean available = !destroyed && pending == null && getActivity().hasWindowFocus()
                    && (CONFIGURED ? ad != null && ad.isReady() : BuildConfig.DEBUG);
            JSObject result = new JSObject();
            result.put("available", available);
            call.resolve(result);
        });
    }

    // The JS promise spans the entire display, including the debug preview.
    @PluginMethod public void show(PluginCall call) {
        main.post(() -> {
            if (destroyed || pending != null || !getActivity().hasWindowFocus()) {
                call.resolve();
                return;
            }
            pending = call;
            try {
                if (!CONFIGURED && BuildConfig.DEBUG) {
                    showPreview();
                } else if (ad != null && ad.isReady()) {
                    ad.showAd(getActivity());
                } else {
                    finish();
                }
            } catch (RuntimeException error) {
                Log.w("Interstitial", "Display failed", error);
                finish();
                scheduleRetry();
            }
        });
    }

    private void showPreview() {
        Dialog dialog = new Dialog(getActivity(), android.R.style.Theme_Material_NoActionBar_Fullscreen);
        preview = dialog;
        LinearLayout content = new LinearLayout(dialog.getContext());
        content.setBackgroundColor(0xff100c24);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        TextView title = new TextView(dialog.getContext());
        title.setText("Тестовая реклама");
        title.setTextSize(24);
        title.setTextColor(0xffe6d5ff);
        content.addView(title, WRAP_CONTENT, WRAP_CONTENT);
        Button resume = new Button(dialog.getContext());
        resume.setText("Продолжить");
        resume.setOnClickListener(view -> dialog.dismiss());
        content.addView(resume, WRAP_CONTENT, WRAP_CONTENT);
        dialog.setContentView(content);
        dialog.setOnDismissListener(ignored -> {
            preview = null;
            finish();
        });
        dialog.show();
        Window window = dialog.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowCompat.getInsetsController(window, window.getDecorView())
                .hide(WindowInsetsCompat.Type.systemBars());
    }

    private void finish() {
        if (pending == null) return;
        PluginCall call = pending;
        pending = null;
        call.resolve();
    }

    @Override public void onAdLoaded(MaxAd ad) { retries = 0; }
    @Override public void onAdLoadFailed(String id, MaxError error) { scheduleRetry(); }
    @Override public void onAdDisplayed(MaxAd ad) {}
    @Override public void onAdClicked(MaxAd ad) {}
    @Override public void onAdHidden(MaxAd ad) { finish(); preload(); }
    @Override public void onAdDisplayFailed(MaxAd ad, MaxError error) { finish(); preload(); }

    @Override protected void handleOnDestroy() {
        destroyed = true;
        main.removeCallbacksAndMessages(null);
        if (preview != null) preview.dismiss();
        finish();
        if (ad != null) ad.destroy();
    }
}
