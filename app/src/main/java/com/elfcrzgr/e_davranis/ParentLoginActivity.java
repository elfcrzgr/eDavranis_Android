package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class ParentLoginActivity extends AppCompatActivity {

    private static final String DEMO_PARENT_EMAIL = SessionHelper.DEMO_PARENT_EMAIL;

    private FirebaseAuth mAuth;
    private TextInputEditText etEmail, etPassword, etSchoolCode;
    private Button btnSubmit, btnToggleMode, btnDemoParent;
    private TextView tvForgotPassword;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_login);
        AuthBackdrop.prepare(this, 0.035f);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        mAuth = FirebaseAuth.getInstance();
        etEmail = findViewById(R.id.etParentEmail);
        etPassword = findViewById(R.id.etParentPassword);
        etSchoolCode = findViewById(R.id.etParentSchoolCode);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        btnSubmit = findViewById(R.id.btnParentSubmit);
        btnToggleMode = findViewById(R.id.btnParentToggleMode);
        btnDemoParent = findViewById(R.id.btnDemoParent);

        String savedSchool = SessionHelper.schoolId(this);
        if (!savedSchool.isEmpty()) {
            etSchoolCode.setText(savedSchool);
        }

        AuthBack.install(this, this::goBack);

        btnSubmit.setOnClickListener(v -> submit());
        btnToggleMode.setOnClickListener(v ->
                startActivity(new Intent(this, ParentRequestActivity.class)));
        tvForgotPassword.setOnClickListener(v -> resetPassword());
        btnDemoParent.setOnClickListener(v -> {
            etEmail.setText(DEMO_PARENT_EMAIL);
            etPassword.setText("123456");
            etSchoolCode.setText("demo-okul");
            submit();
        });

        updateModeUi();
    }

    private void goBack() {
        AuthBack.returnToRoot(this);
    }

    private void updateModeUi() {
        btnSubmit.setText(isLoading ? "BEKLEYİN..." : "GİRİŞ YAP");
        btnToggleMode.setText("Veli Kayıt Başvurusu");
        btnSubmit.setEnabled(!isLoading);
        btnDemoParent.setEnabled(!isLoading);
        btnToggleMode.setEnabled(!isLoading);
    }

    private String textOf(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void submit() {
        String email = textOf(etEmail);
        String password = textOf(etPassword);
        String school = SessionHelper.sanitizeSchool(textOf(etSchoolCode));

        if (email.isEmpty() || password.isEmpty() || school.isEmpty()) {
            show("Lütfen tüm alanları doldurun.");
            return;
        }

        isLoading = true;
        updateModeUi();
        SessionHelper.setRole(this, SessionHelper.ROLE_PARENT);
        signIn(email, password, school);
    }

    private void signIn(String email, String password, String school) {
        String failText = "Giriş başarısız. E-posta, şifre veya okul kodu hatalı olabilir.";
        mAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                show(failText);
                return;
            }
            String uid = task.getResult().getUser().getUid();
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            db.collection("Schools").document(school)
                    .collection("Parents").document(uid)
                    .get(Source.SERVER)
                    .addOnCompleteListener(docTask -> {
                        if (docTask.isSuccessful() && docTask.getResult() != null && docTask.getResult().exists()) {
                            finishLogin(school, email);
                            return;
                        }
                        db.collection("Schools").document(school)
                                .collection("ParentRequests")
                                .whereEqualTo("parentUid", uid)
                                .get(Source.SERVER)
                                .addOnCompleteListener(requestTask -> {
                                    if (requestTask.isSuccessful()
                                            && requestTask.getResult() != null
                                            && !requestTask.getResult().isEmpty()) {
                                        finishLogin(school, email);
                                        return;
                                    }
                                    ParentPush.removeDeviceToken(this, school, uid, () -> {
                                        mAuth.signOut();
                                        show(failText);
                                    });
                                });
                    });
        });
    }

    private void finishLogin(String school, String email) {
        isLoading = false;
        SessionHelper.saveSession(this, school, email, SessionHelper.ROLE_PARENT);
        Intent intent = new Intent(this, ParentActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void resetPassword() {
        String email = textOf(etEmail);
        if (email.isEmpty()) {
            show("Önce e-posta adresinizi yazın.");
            return;
        }
        mAuth.sendPasswordResetEmail(email).addOnCompleteListener(task ->
                show(task.isSuccessful()
                        ? "Kayıtlıysa sıfırlama e-postası gönderildi."
                        : "E-posta gönderilemedi."));
    }

    private void show(String message) {
        isLoading = false;
        updateModeUi();
        new AlertDialog.Builder(this)
                .setTitle("Uyarı")
                .setMessage(message)
                .setPositiveButton("Tamam", null)
                .show();
    }
}
