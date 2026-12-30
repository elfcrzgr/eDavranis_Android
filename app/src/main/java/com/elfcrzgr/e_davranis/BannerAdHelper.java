package com.elfcrzgr.e_davranis;

import android.view.ViewGroup;
import androidx.annotation.NonNull;
import com.unity3d.mediation.LevelPlayAdError;
import com.unity3d.mediation.LevelPlayAdInfo;
import com.unity3d.mediation.banner.LevelPlayBannerAdView;
import com.unity3d.mediation.banner.LevelPlayBannerAdViewListener;

public final class BannerAdHelper {

    public static final String BANNER_AD_UNIT_ID = "3eikdzud8jsld151";

    public static void attach(@NonNull ViewGroup container) {
        AdsManager.getInstance().runWhenReady(() -> {
            LevelPlayBannerAdView banner = new LevelPlayBannerAdView(container.getContext(), BANNER_AD_UNIT_ID);
            banner.setBannerListener(new LevelPlayBannerAdViewListener() {
                @Override public void onAdLoaded(@NonNull LevelPlayAdInfo adInfo) {
                    android.util.Log.d("BannerAd", "Banner yüklendi, network: " + adInfo.getAdNetwork()
                            + " | instance: " + adInfo.getAdUnitId());
                }
                @Override public void onAdLoadFailed(@NonNull LevelPlayAdError error) {
                    android.util.Log.e("BannerAd", "Banner YÜKLENEMEDİ: "         // <-- YENİ SATIR
                            + error.getErrorCode() + " - " + error.getErrorMessage()); // <-- YENİ SATIR
                }
                @Override public void onAdDisplayed(@NonNull LevelPlayAdInfo adInfo) {}
                @Override public void onAdDisplayFailed(@NonNull LevelPlayAdInfo adInfo, @NonNull LevelPlayAdError error) {}
                @Override public void onAdClicked(@NonNull LevelPlayAdInfo adInfo) {}
                @Override public void onAdExpanded(@NonNull LevelPlayAdInfo adInfo) {}
                @Override public void onAdCollapsed(@NonNull LevelPlayAdInfo adInfo) {}
                @Override public void onAdLeftApplication(@NonNull LevelPlayAdInfo adInfo) {}
            });
            container.removeAllViews();
            container.addView(banner, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            banner.loadAd();
        });
    }



}