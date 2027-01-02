package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

public class RootLoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent home = SessionHelper.homeIntent(this);
        if (home != null) {
            startActivity(home);
            finish();
            return;
        }

        setContentView(R.layout.activity_root_login);
        AuthBackdrop.prepare(this, 0.055f);
        sizeRootLogo();

        Button btnTeacher = findViewById(R.id.btnTeacherLogin);
        Button btnParent = findViewById(R.id.btnParentLogin);

        btnTeacher.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));
        btnParent.setOnClickListener(v ->
                startActivity(new Intent(this, ParentLoginActivity.class)));
    }

    private void sizeRootLogo() {
        ImageView logo = findViewById(R.id.ivRootLogo);
        if (logo == null) return;
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        float widthDp = metrics.widthPixels / metrics.density;
        float heightDp = metrics.heightPixels / metrics.density;
        float logoDp = Math.min(widthDp * 0.45f, heightDp * 0.24f);
        logoDp = Math.max(140f, Math.min(240f, logoDp));
        int sizePx = Math.round(logoDp * metrics.density);
        ViewGroup.LayoutParams params = logo.getLayoutParams();
        params.width = sizePx;
        params.height = sizePx;
        logo.setLayoutParams(params);
    }
}
