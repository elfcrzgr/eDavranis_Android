package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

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

        Button btnTeacher = findViewById(R.id.btnTeacherLogin);
        Button btnParent = findViewById(R.id.btnParentLogin);

        btnTeacher.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));
        btnParent.setOnClickListener(v ->
                startActivity(new Intent(this, ParentLoginActivity.class)));
    }
}
