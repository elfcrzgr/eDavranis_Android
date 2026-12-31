package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private EditText etEmail, etPassword, etSchoolCode;
    private Button btnLogin, btnDemoLogin;
    private TextView tvRegister;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (SessionHelper.homeIntent(this) != null && !SessionHelper.isParent(this)) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_login);
        AuthBackdrop.prepare(this, 0.035f);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        mAuth = FirebaseAuth.getInstance();
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etSchoolCode = findViewById(R.id.etSchoolCode);
        btnLogin = findViewById(R.id.btnLogin);
        btnDemoLogin = findViewById(R.id.btnDemoLogin);
        tvRegister = findViewById(R.id.tvRegister);

        String savedEmail = SessionHelper.prefs(this).getString(SessionHelper.KEY_EMAIL, "");
        String savedSchool = SessionHelper.schoolId(this);
        if (!savedEmail.isEmpty()) etEmail.setText(savedEmail);
        if (!savedSchool.isEmpty()) etSchoolCode.setText(savedSchool);

        etEmail.clearFocus();
        etPassword.clearFocus();
        etSchoolCode.clearFocus();

        tvRegister.setOnClickListener(v -> {
            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:ferhat_coker@yahoo.com"));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "E-Davranis Sistemi Kayit Talebi");
            try {
                startActivity(emailIntent);
            } catch (android.content.ActivityNotFoundException ex) {
                show("Telefonda bir e-posta uygulaması bulunamadı!");
            }
        });

        findViewById(R.id.btnAuthBack).setOnClickListener(v -> AuthBack.returnToRoot(this));
        AuthBack.install(this, () -> AuthBack.returnToRoot(this));

        btnLogin.setOnClickListener(v -> performLogin());
        btnDemoLogin.setOnClickListener(v -> {
            etSchoolCode.setText("demo-okul");
            etEmail.setText("demo@edavranis.com");
            etPassword.setText("123456");
            performLogin();
        });
    }

    private String textOf(EditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    private void performLogin() {
        String email = textOf(etEmail).trim();
        String password = textOf(etPassword);
        String school = SessionHelper.sanitizeSchool(textOf(etSchoolCode));

        if (email.isEmpty() || password.isEmpty() || textOf(etSchoolCode).trim().isEmpty()) {
            show("Lütfen tüm alanları doldurun!");
            return;
        }
        if (school.isEmpty()) {
            loginFailed();
            return;
        }

        setLoading(true);
        mAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null
                    || task.getResult().getUser().getEmail() == null) {
                loginFailed();
                return;
            }

            String userEmail = task.getResult().getUser().getEmail();
            FirebaseFirestore.getInstance()
                    .collection("Schools").document(school)
                    .collection("Teachers").document(userEmail)
                    .get(Source.SERVER)
                    .addOnCompleteListener(docTask -> {
                        if (!docTask.isSuccessful()
                                || docTask.getResult() == null
                                || !docTask.getResult().exists()) {
                            mAuth.signOut();
                            loginFailed();
                            return;
                        }
                        setLoading(false);
                        SessionHelper.saveSession(this, school, email, SessionHelper.ROLE_TEACHER);
                        Intent intent = new Intent(this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    });
        });
    }

    private void loginFailed() {
        setLoading(false);
        show("Giriş başarısız. E-posta, şifre veya okul kodu hatalı olabilir.");
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        btnLogin.setEnabled(!loading);
        btnLogin.setText(loading ? "GİRİŞ YAPILIYOR..." : "GİRİŞ YAP");
        btnDemoLogin.setEnabled(!loading);
    }

    private void show(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Uyarı")
                .setMessage(message)
                .setPositiveButton("Tamam", null)
                .show();
    }
}
