package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;

public class ParentRequestActivity extends AppCompatActivity {
    public static final String EXTRA_ADD_STUDENT = "ADD_STUDENT";

    private boolean addStudent;
    private boolean loading;
    private CheckBox cbKvkk;
    private TextInputEditText etSchool, etName, etPhone, etEmail, etPassword, etStudentName, etClass, etStudentNo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_request);
        addStudent = getIntent().getBooleanExtra(EXTRA_ADD_STUDENT, false);

        cbKvkk = findViewById(R.id.cbKvkk);
        cbKvkk.setChecked(false);
        etSchool = findViewById(R.id.etRequestSchool);
        etName = findViewById(R.id.etRequestParentName);
        etPhone = findViewById(R.id.etRequestPhone);
        etEmail = findViewById(R.id.etRequestEmail);
        etPassword = findViewById(R.id.etRequestPassword);
        etStudentName = findViewById(R.id.etRequestStudentName);
        etClass = findViewById(R.id.etRequestClass);
        etStudentNo = findViewById(R.id.etRequestStudentNo);

        if (addStudent) {
            etSchool.setText(SessionHelper.schoolId(this));
            etSchool.setEnabled(false);
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null) etEmail.setText(user.getEmail());
            etEmail.setEnabled(false);
            findViewById(R.id.tilRequestPassword).setVisibility(View.GONE);
        } else {
            String saved = SessionHelper.schoolId(this);
            if (!saved.isEmpty()) etSchool.setText(saved);
        }

        findViewById(R.id.btnReadKvkk).setOnClickListener(v -> showKvkk());
        findViewById(R.id.btnSubmitRequest).setOnClickListener(v -> submit());
    }

    private void showKvkk() {
        new AlertDialog.Builder(this)
                .setTitle("KVKK Aydınlatma Metni")
                .setMessage(KvkkText.BODY)
                .setPositiveButton("Okudum", (d, w) -> cbKvkk.setChecked(true))
                .setNegativeButton("Kapat", null)
                .show();
    }

    private String text(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void submit() {
        if (loading) return;
        if (!cbKvkk.isChecked()) {
            show("Başvuru için KVKK Aydınlatma Metni'ni okuyup onaylamanız gerekir.");
            return;
        }
        String school = SessionHelper.sanitizeSchool(text(etSchool));
        String name = text(etName);
        String phone = text(etPhone);
        String email = text(etEmail);
        String password = text(etPassword);
        String studentName = text(etStudentName);
        String studentClass = text(etClass);
        String studentNo = ParentRequests.cleanStudentNo(text(etStudentNo));
        if (school.isEmpty() || name.isEmpty() || phone.isEmpty() || email.isEmpty()
                || studentName.isEmpty() || studentClass.isEmpty() || studentNo.isEmpty()
                || (!addStudent && password.isEmpty())) {
            show("Lütfen tüm alanları doldurun.");
            return;
        }
        loading = true;
        if (addStudent) {
            sendRequest(school, name, phone, studentName, studentClass, studentNo, false);
            return;
        }
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        sendRequest(school, name, phone, studentName, studentClass, studentNo, true);
                        return;
                    }
                    if (task.getException() instanceof FirebaseAuthUserCollisionException) {
                        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                                .addOnCompleteListener(signIn -> {
                                    if (!signIn.isSuccessful()) {
                                        loading = false;
                                        show("Bu e-posta kayıtlı, şifre hatalı.");
                                        return;
                                    }
                                    sendRequest(school, name, phone, studentName, studentClass, studentNo, true);
                                });
                        return;
                    }
                    loading = false;
                    show("Hesap oluşturulamadı. E-postayı kontrol edin; şifre en az 6 karakter olmalı.");
                });
    }

    private void sendRequest(String school, String name, String phone, String studentName,
                             String studentClass, String studentNo, boolean openHome) {
        ParentRequests.submit(school, name, phone, studentName, studentClass, studentNo, error -> {
            loading = false;
            if (error != null) {
                show(error);
                return;
            }
            if (openHome) {
                SessionHelper.saveSession(this, school, text(etEmail), SessionHelper.ROLE_PARENT);
                Intent intent = new Intent(this, ParentActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Başvurunuz onay bekliyor")
                        .setMessage("Yeni öğrenci başvurunuz okul yönetimine iletildi.")
                        .setPositiveButton("Tamam", (d, w) -> finish())
                        .show();
            }
        });
    }

    private void show(String message) {
        new AlertDialog.Builder(this).setTitle("Uyarı").setMessage(message)
                .setPositiveButton("Tamam", null).show();
    }
}
