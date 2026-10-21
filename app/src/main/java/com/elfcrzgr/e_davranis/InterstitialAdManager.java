package com.elfcrzgr.e_davranis;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.unity3d.mediation.LevelPlayAdError;
import com.unity3d.mediation.LevelPlayAdInfo;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAd;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAdListener;

public final class InterstitialAdManager implements LevelPlayInterstitialAdListener {

    private static final String INTERSTITIAL_AD_UNIT_ID = "m3cs0fuk8yaysdqd";

    private LevelPlayInterstitialAd interstitialAd;
    private int clickCount = 0;
    private boolean adReady = false;

    public InterstitialAdManager() {
        AdsManager.getInstance().runWhenReady(() -> {
            interstitialAd = new LevelPlayInterstitialAd(INTERSTITIAL_AD_UNIT_ID);
            interstitialAd.setListener(this);
            interstitialAd.loadAd();
        });
    }

    /** Öğrenci satırına her tıklamada çağrılır; her 3 tıklamada bir reklam gösterir. */
    public void showAdIfReady(@NonNull AppCompatActivity activity) {
        clickCount++;
        if (clickCount % 3 != 0) return;

        if (interstitialAd != null && adReady) {
            interstitialAd.showAd(activity);
        } else if (interstitialAd != null) {
            interstitialAd.loadAd();
        }
    }

    @Override public void onAdLoaded(@NonNull LevelPlayAdInfo adInfo) {
        adReady = true;
        android.util.Log.d("InterstitialAd", "Interstitial yüklendi, network: " + adInfo.getAdNetwork());
    }
    @Override public void onAdLoadFailed(@NonNull LevelPlayAdError error) {
        adReady = false;
        android.util.Log.e("InterstitialAd", "Interstitial YÜKLENEMEDİ: "         // <-- YENİ SATIR
                + error.getErrorCode() + " - " + error.getErrorMessage());        // <-- YENİ SATIR
    }
    @Override public void onAdDisplayed(@NonNull LevelPlayAdInfo adInfo) {}
    @Override public void onAdDisplayFailed(@NonNull LevelPlayAdError error, @NonNull LevelPlayAdInfo adInfo) {
        if (interstitialAd != null) interstitialAd.loadAd();
    }
    @Override public void onAdClicked(@NonNull LevelPlayAdInfo adInfo) {}
    @Override public void onAdClosed(@NonNull LevelPlayAdInfo adInfo) {
        adReady = false;
        if (interstitialAd != null) interstitialAd.loadAd();
    }
    @Override public void onAdInfoChanged(@NonNull LevelPlayAdInfo adInfo) {}
}