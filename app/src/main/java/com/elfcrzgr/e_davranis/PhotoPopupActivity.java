package com.elfcrzgr.e_davranis;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;

public class PhotoPopupActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photo_popup);

        ImageView ivLarge = findViewById(R.id.ivLargeProfile);
        String url = getIntent().getStringExtra("PHOTO_URL");

        // Önemli: Geçişin pürüzsüz olması için küçük resimdeki Glide ayarlarıyla aynı olmalı
        Glide.with(this)
                .load(url)
                .circleCrop()
                .into(ivLarge);
    }

    // Boşluğa veya resme tıklandığında geri uçarak kapansın
    public void finishActivity(View v) {
        supportFinishAfterTransition();
    }

    @Override
    public void onBackPressed() {
        supportFinishAfterTransition();
    }
}