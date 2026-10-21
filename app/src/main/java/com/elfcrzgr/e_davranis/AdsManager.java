package com.elfcrzgr.e_davranis;

import android.content.Context;
import androidx.annotation.NonNull;
import com.unity3d.mediation.LevelPlay;
import com.unity3d.mediation.LevelPlayConfiguration;
import com.unity3d.mediation.LevelPlayInitError;
import com.unity3d.mediation.LevelPlayInitListener;
import com.unity3d.mediation.LevelPlayInitRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * LevelPlay SDK init sürecinin tamamlanıp tamamlanmadığını uygulama genelinde
 * takip eden singleton. SDK hazır olmadan reklam yüklemeye çalışılırsa hata
 * alınıyordu; bu yapı sayesinde tüm çağrılar "init success" callback'ine
 * kadar bekletiliyor. (iOS AdsManager.swift'in Android karşılığı)
 */
public final class AdsManager {

    private static final String APP_KEY = "281e85a2d";

    private static final AdsManager INSTANCE = new AdsManager();
    public static AdsManager getInstance() { return INSTANCE; }

    private volatile boolean sdkReady = false;
    private boolean initStarted = false;
    private final List<Runnable> pendingCallbacks = new ArrayList<>();

    private AdsManager() {}

    public boolean isSdkReady() { return sdkReady; }

    public synchronized void initialize(@NonNull Context context) {
        if (initStarted) return;
        initStarted = true;

        LevelPlayInitRequest initRequest = new LevelPlayInitRequest.Builder(APP_KEY).build();

        LevelPlay.init(context.getApplicationContext(), initRequest, new LevelPlayInitListener() {
            @Override
            public void onInitSuccess(@NonNull LevelPlayConfiguration configuration) {
                android.util.Log.d("AdsManager", "LevelPlay init BAŞARILI");   // <-- YENİ SATIR
                sdkReady = true;
                runPendingCallbacks();
            }

            @Override
            public void onInitFailed(@NonNull LevelPlayInitError error) {
                android.util.Log.e("AdsManager", "LevelPlay init BAŞARISIZ: " // <-- YENİ SATIR
                        + error.getErrorCode() + " - " + error.getErrorMessage()); // <-- YENİ SATIR
                initStarted = false;
            }
        });
    }

    /** SDK hazır olduğunda çalıştırılmak üzere işlem kuyruğa eklenir. */
    public synchronized void runWhenReady(@NonNull Runnable action) {
        android.util.Log.d("AdsManager", "runWhenReady çağrıldı, sdkReady=" + sdkReady); // YENİ
        if (sdkReady) action.run();
        else pendingCallbacks.add(action);
    }

    private synchronized void runPendingCallbacks() {
        for (Runnable r : pendingCallbacks) r.run();
        pendingCallbacks.clear();
    }
}