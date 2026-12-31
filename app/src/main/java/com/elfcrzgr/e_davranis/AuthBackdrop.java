package com.elfcrzgr.e_davranis;

import android.app.Activity;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.widget.ImageView;

final class AuthBackdrop {

    private AuthBackdrop() {}

    static void prepare(Activity activity, float watermarkAlpha) {
        ImageView watermark = activity.findViewById(R.id.ivAuthWatermark);
        if (watermark == null) return;
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);
        watermark.setColorFilter(new ColorMatrixColorFilter(matrix));
        watermark.setAlpha(watermarkAlpha);
        watermark.setClickable(false);
        watermark.setFocusable(false);
    }
}
