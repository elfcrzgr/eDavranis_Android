package com.elfcrzgr.e_davranis;

import android.app.Activity;
import android.content.Intent;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

final class AuthBack {

    private AuthBack() {}

    static void install(AppCompatActivity activity, Runnable onBack) {
        activity.getOnBackPressedDispatcher().addCallback(activity, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                onBack.run();
            }
        });
    }

    static void returnToRoot(Activity activity) {
        if (activity.isTaskRoot()) {
            Intent intent = new Intent(activity, RootLoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        }
        activity.finish();
    }
}
