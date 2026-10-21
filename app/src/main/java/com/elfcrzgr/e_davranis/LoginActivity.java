package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.WindowManager; // YENİ: Klavye kontrolü için eklendi
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private EditText etEmail, etPassword, etSchoolCode;
    private Button btnLogin, btnDemoLogin;
    private TextView tvRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // YENİ: Sayfa açıldığında klavyenin otomatik fırlamasını engeller
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        mAuth = FirebaseAuth.getInstance();
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etSchoolCode = findViewById(R.id.etSchoolCode);
        btnLogin = findViewById(R.id.btnLogin);
        btnDemoLogin = findViewById(R.id.btnDemoLogin);
        tvRegister = findViewById(R.id.tvRegister);

        // Zaten giriş yapılmışsa direkt ana sayfaya
        if (mAuth.getCurrentUser() != null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }

        // --- YENİ: HAFIZADAKİ BİLGİLERİ OTOMATİK DOLDURMA ---
        SharedPreferences pref = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        String savedEmail = pref.getString("savedEmail", "");
        String savedSchool = pref.getString("schoolID", "");

        if (!savedEmail.isEmpty()) {
            etEmail.setText(savedEmail);
        }
        if (!savedSchool.isEmpty()) {
            etSchoolCode.setText(savedSchool);
        }

        // Klavyenin açılmaması için kutulardaki otomatik odaklanmayı temizliyoruz
        etEmail.clearFocus();
        etPassword.clearFocus();
        etSchoolCode.clearFocus();


        String text = tvRegister.getText().toString();
        String mail = "ferhat_coker@yahoo.com";
        int start = text.indexOf(mail);
        int end = start + mail.length();

        if (start != -1) {
            SpannableStringBuilder ssb = new SpannableStringBuilder(text);
            // Sadece mail kısmını kalın (bold) yap
            ssb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tvRegister.setText(ssb);
        }


        // İLETİŞİM YAZISINA TIKLAYINCA MAİL UYGULAMASINI AÇMA
        tvRegister.setOnClickListener(v -> {
            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:ferhat_coker@yahoo.com"));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "E-Davranış Sistemi Kayıt Talebi");
            emailIntent.putExtra(Intent.EXTRA_TEXT, "Merhaba,\n\nOkulumuzu E-Davranış sistemine dahil etmek istiyoruz. Bilgi alabilir miyiz?\n\nOkul Adı: \nİletişim Bilgisi: ");

            try {
                startActivity(Intent.createChooser(emailIntent, "E-posta gönder..."));
            } catch (android.content.ActivityNotFoundException ex) {
                showCustomMessage("Telefonda bir e-posta uygulaması bulunamadı!", true);
            }
        });

        // NORMAL GİRİŞ BUTONU
        btnLogin.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString().trim();
            String school = etSchoolCode.getText().toString().trim();

            if (email.isEmpty() || pass.isEmpty() || school.isEmpty()) {
                showCustomMessage("Lütfen tüm alanları doldurun!", true);
                return;
            }

            btnLogin.setEnabled(false);
            btnLogin.setText("GİRİŞ YAPILIYOR...");

            mAuth.signInWithEmailAndPassword(email, pass).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    // YENİ: Başarılı girişte E-POSTA ve OKUL KODUNU hafızaya kaydet
                    SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
                    preferences.edit()
                            .putString("schoolID", school.toLowerCase())
                            .putString("savedEmail", email)
                            .apply();

                    startActivity(new Intent(LoginActivity.this, MainActivity.class));
                    finish();
                } else {
                    // HATA DURUMU
                    btnLogin.setEnabled(true);
                    btnLogin.setText("GİRİŞ YAP");

                    Exception e = task.getException();
                    String errorMessage = "Giriş başarısız oldu. Lütfen tekrar deneyin.";

                    if (e instanceof FirebaseAuthInvalidCredentialsException || e instanceof FirebaseAuthInvalidUserException) {
                        errorMessage = "E-posta veya şifre hatalı!";
                    } else if (e != null && e.getMessage() != null && e.getMessage().contains("credential is incorrect")) {
                        errorMessage = "E-posta veya şifre hatalı!";
                    } else if (e != null) {
                        errorMessage = "Bağlantı hatası: İnternet bağlantınızı kontrol ediniz.";
                    }

                    showCustomMessage(errorMessage, true);
                }
            });
        });

        // --- DEMO BUTONU TIKLAMA OLAYI ---
        btnDemoLogin.setOnClickListener(v -> {
            etSchoolCode.setText("demo-okul");
            etEmail.setText("demo@edavranis.com");
            etPassword.setText("123456");

            // Bilgileri doldurduktan sonra otomatik olarak Giriş butonuna basılmış gibi davran
            btnLogin.performClick();
        });
    }

    // --- MODERN SNACKBAR BİLDİRİM SİSTEMİ ---
    private void showCustomMessage(String message, boolean isError) {
        View rootView = findViewById(android.R.id.content);
        Snackbar snackbar = Snackbar.make(rootView, message, Snackbar.LENGTH_LONG);

        if (isError) {
            snackbar.setBackgroundTint(Color.parseColor("#ea4335")); // Kırmızı
        } else {
            snackbar.setBackgroundTint(Color.parseColor("#34a853")); // Yeşil
        }

        snackbar.setTextColor(Color.WHITE);
        snackbar.show();
    }
}