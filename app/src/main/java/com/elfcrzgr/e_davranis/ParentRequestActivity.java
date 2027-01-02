package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

public class ParentRequestActivity extends AppCompatActivity {
    public static final String EXTRA_ADD_STUDENT = "ADD_STUDENT";

    private boolean addStudent;
    private boolean loading;
    private CheckBox cbKvkk;
    private TextInputEditText etName, etPhone, etEmail, etPassword, etStudentName, etStudentNo, etClassFallback;
    private AutoCompleteTextView actClass;
    private View classDropdown;
    private View classFallback;
    private boolean classListAvailable;
    private SchoolPicker schoolPicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_request);
        addStudent = getIntent().getBooleanExtra(EXTRA_ADD_STUDENT, false);

        cbKvkk = findViewById(R.id.cbKvkk);
        cbKvkk.setChecked(false);
        etName = findViewById(R.id.etRequestParentName);
        etPhone = findViewById(R.id.etRequestPhone);
        installPhoneFormatter();
        etEmail = findViewById(R.id.etRequestEmail);
        etPassword = findViewById(R.id.etRequestPassword);
        etStudentName = findViewById(R.id.etRequestStudentName);
        etStudentNo = findViewById(R.id.etRequestStudentNo);
        actClass = findViewById(R.id.actRequestClass);
        etClassFallback = findViewById(R.id.etRequestClassFallback);
        etStudentName.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        etStudentNo.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        etClassFallback.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        actClass.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        etName.setAutofillHints(View.AUTOFILL_HINT_NAME);
        etPhone.setAutofillHints(View.AUTOFILL_HINT_PHONE);
        etEmail.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);
        etPassword.setAutofillHints("newPassword");
        classDropdown = findViewById(R.id.tilRequestClass);
        classFallback = findViewById(R.id.tilRequestClassFallback);
        actClass.setOnClickListener(v -> actClass.showDropDown());

        schoolPicker = new SchoolPicker(
                findViewById(R.id.schoolPicker),
                SessionHelper.schoolId(this),
                addStudent);
        schoolPicker.setSelectionListener(this::showClassesForSchool);

        if (addStudent) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null) etEmail.setText(user.getEmail());
            etEmail.setEnabled(false);
            findViewById(R.id.tilRequestPassword).setVisibility(View.GONE);
        }

        findViewById(R.id.btnReadKvkk).setOnClickListener(v -> showKvkk());
        findViewById(R.id.btnSubmitRequest).setOnClickListener(v -> submit());
    }

    private void showKvkk() {
        AppDialog.confirm(this, AppDialog.Tone.INFO, "KVKK Aydınlatma Metni", KvkkText.BODY,
                "Okudum", "Kapat", () -> cbKvkk.setChecked(true));
    }

    private void installPhoneFormatter() {
        etPhone.addTextChangedListener(new TextWatcher() {
            private boolean editing;

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable editable) {
                if (editing) return;
                String formatted = PhoneFormat.display(editable.toString());
                if (formatted.equals(editable.toString())) return;
                editing = true;
                etPhone.setText(formatted);
                etPhone.setSelection(formatted.length());
                editing = false;
            }
        });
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
        String school = schoolPicker.selectedId();
        String name = text(etName);
        String phone = PhoneFormat.display(text(etPhone));
        if (!PhoneFormat.isValidMobile(phone)) {
            show("Lütfen geçerli bir cep telefonu girin (örn: 0(533) 919 16 00).");
            return;
        }
        String email = text(etEmail);
        String password = text(etPassword);
        String studentName = text(etStudentName);
        String studentClass = classListAvailable
                ? (actClass.getText() == null ? "" : actClass.getText().toString().trim())
                : text(etClassFallback);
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
                AppDialog.success(this, "Başvurunuz onay bekliyor",
                        "Yeni öğrenci başvurunuz okul yönetimine iletildi.", this::finish);
            }
        });
    }

    private void showClassesForSchool(SchoolDirectory.School school) {
        List<String> classes = school == null ? java.util.Collections.emptyList() : school.classes;
        classListAvailable = classes != null && !classes.isEmpty();
        classDropdown.setVisibility(classListAvailable ? View.VISIBLE : View.GONE);
        classFallback.setVisibility(classListAvailable ? View.GONE : View.VISIBLE);
        actClass.setText("", false);
        etClassFallback.setText("");
        if (classListAvailable) {
            actClass.setAdapter(new ArrayAdapter<>(this, R.layout.item_school_dropdown, classes));
        }
    }

    private void show(String message) {
        AppDialog.info(this, "Uyarı", message);
    }
}
