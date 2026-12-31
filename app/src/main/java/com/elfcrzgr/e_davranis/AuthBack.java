package com.elfcrzgr.e_davranis;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

final class AuthBack {

    private AuthBack() {}

    static void install(AppCompatActivity activity, Runnable onBack) {
        View back = activity.findViewById(R.id.btnAuthBack);
        if (back != null) {
            back.bringToFront();
            back.setClickable(true);
            back.setFocusable(true);
            back.setElevation(8f * activity.getResources().getDisplayMetrics().density);
            back.setOnClickListener(v -> onBack.run());
            ViewCompat.setOnApplyWindowInsetsListener(back, (view, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
                int extra = Math.round(4 * activity.getResources().getDisplayMetrics().density);
                params.topMargin = bars.top + extra;
                params.setMarginStart(bars.left + extra);
                view.setLayoutParams(params);
                return insets;
            });
            ViewCompat.requestApplyInsets(back);
        }

        activity.getOnBackPressedDispatcher().addCallback(activity, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                onBack.run();
            }
        });
    }

    static void returnToRoot(Activity activity) {
        if (!activity.isTaskRoot()) {
            activity.finish();
            return;
        }
        Intent intent = new Intent(activity, RootLoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
