package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class ParentLoginActivity extends AppCompatActivity {

    private static final String DEMO_PARENT_EMAIL = SessionHelper.DEMO_PARENT_EMAIL;

    private FirebaseAuth mAuth;
    private TextInputEditText etEmail, etPassword, etSchoolCode, etInviteCode;
    private TextInputLayout tilInviteCode;
    private TextView tvSubtitle, tvForgotPassword;
    private Button btnSubmit, btnToggleMode, btnDemoParent;
    private boolean isNew = false;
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
        etInviteCode = findViewById(R.id.etInviteCode);
        tilInviteCode = findViewById(R.id.tilInviteCode);
        tvSubtitle = findViewById(R.id.tvParentSubtitle);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        btnSubmit = findViewById(R.id.btnParentSubmit);
        btnToggleMode = findViewById(R.id.btnParentToggleMode);
        btnDemoParent = findViewById(R.id.btnDemoParent);

        String savedSchool = SessionHelper.schoolId(this);
        if (!savedSchool.isEmpty()) {
            etSchoolCode.setText(savedSchool);
        }

        findViewById(R.id.btnAuthBack).setOnClickListener(v -> goBack());
        AuthBack.install(this, this::goBack);

        btnSubmit.setOnClickListener(v -> submit());
        btnToggleMode.setOnClickListener(v -> {
            isNew = !isNew;
            updateModeUi();
        });
        tvForgotPassword.setOnClickListener(v -> resetPassword());
        btnDemoParent.setOnClickListener(v -> {
            etEmail.setText(DEMO_PARENT_EMAIL);
            etPassword.setText("123456");
            etSchoolCode.setText("demo-okul");
            isNew = false;
            updateModeUi();
            submit();
        });

        updateModeUi();
    }

    private void goBack() {
        if (isNew) {
            isNew = false;
            updateModeUi();
            return;
        }
        AuthBack.returnToRoot(this);
    }

    private void updateModeUi() {
        tvSubtitle.setText(isNew ? "Veli hesabı oluşturun" : "Öğrencinizin davranışlarını takip edin");
        tilInviteCode.setVisibility(isNew ? View.VISIBLE : View.GONE);
        btnSubmit.setText(isLoading ? "BEKLEYİN..." : (isNew ? "HESAP OLUŞTUR" : "GİRİŞ YAP"));
        btnToggleMode.setText(isNew ? "Hesabım var, giriş yap" : "İlk kez giriyorum (davet kodum var)");
        tvForgotPassword.setVisibility(isNew ? View.GONE : View.VISIBLE);
        btnSubmit.setEnabled(!isLoading);
        btnDemoParent.setEnabled(!isLoading);
    }

    private String textOf(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void submit() {
        String email = textOf(etEmail);
        String password = textOf(etPassword);
        String school = SessionHelper.sanitizeSchool(textOf(etSchoolCode));
        String code = textOf(etInviteCode);

        if (email.isEmpty() || password.isEmpty() || school.isEmpty() || (isNew && code.isEmpty())) {
            show("Lütfen tüm alanları doldurun.");
            return;
        }

        isLoading = true;
        updateModeUi();
        SessionHelper.setRole(this, SessionHelper.ROLE_PARENT);

        if (isNew) register(email, password, school, code);
        else signIn(email, password, school);
    }

    private void register(String email, String password, String school, String code) {
        mAuth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null && task.getResult().getUser() != null) {
                link(task.getResult().getUser(), school, code);
                return;
            }
            Exception error = task.getException();
            if (error instanceof FirebaseAuthUserCollisionException) {
                mAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(signInTask -> {
                    if (!signInTask.isSuccessful() || signInTask.getResult() == null) {
                        show("Bu e-posta kayıtlı, şifre hatalı.");
                        return;
                    }
                    link(null, school, code);
                });
            } else {
                show("Hesap oluşturulamadı. E-postayı kontrol edin; şifre en az 6 karakter olmalı.");
            }
        });
    }

    private void link(FirebaseUser newUser, String school, String code) {
        ParentAccount.redeem(school, code, error -> {
            if (error != null) {
                if (newUser != null) {
                    newUser.delete().addOnCompleteListener(ignored -> show(error));
                } else {
                    FirebaseUser signedIn = mAuth.getCurrentUser();
                    ParentPush.removeDeviceToken(this, school,
                            signedIn != null ? signedIn.getUid() : null,
                            () -> {
                                mAuth.signOut();
                                show(error);
                            });
                }
                return;
            }
            finishLogin(school, textOf(etEmail));
        });
    }

    private void signIn(String email, String password, String school) {
        String failText = "Giriş başarısız. E-posta, şifre veya okul kodu hatalı olabilir.";
        mAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                show(failText);
                return;
            }
            String uid = task.getResult().getUser().getUid();
            FirebaseFirestore.getInstance()
                    .collection("Schools").document(school)
                    .collection("Parents").document(uid)
                    .get(Source.SERVER)
                    .addOnCompleteListener(docTask -> {
                        if (!docTask.isSuccessful()
                                || docTask.getResult() == null
                                || !docTask.getResult().exists()) {
                            ParentPush.removeDeviceToken(this, school, uid, () -> {
                                mAuth.signOut();
                                show(failText);
                            });
                            return;
                        }
                        finishLogin(school, email);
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
