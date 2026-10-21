package com.elfcrzgr.e_davranis;

import android.app.Application;

public class EDavranisApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AdsManager.getInstance().initialize(this);
    }
}