package com.elfcrzgr.e_davranis;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.firestore.FieldValue;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
// EKLENEN KISIM: Play Store Güncelleme Kütüphaneleri
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.UpdateAvailability;
import java.util.*;

public class MainActivity extends AppCompatActivity {

    private RecyclerView rvStudents;
    private StudentAdapter adapter;
    private List<Student> allStudents = new ArrayList<>();
    private List<Student> displayList = new ArrayList<>();
    private EditText etSearchNameNo, etSearchClass;
    private ImageButton btnSortOptions;
    private int currentSortType = 4; // VARSAYILAN: 4 (En Son İşlem Görenler)
    private TextView tvWelcome, tvLogout, tvParentRequests;
    private FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String schoolID = "";
    private InterstitialAdManager interstitialAdManager;
    private ListenerRegistration studentListener;

    private boolean onlyMine = false;
    private Set<String> myStudentNos = new HashSet<>();



    @Override
    protected void onResume() {
        super.onResume();
        guncelleOgretmenAktivite(); // Her öne gelişte çağır

        if (onlyMine) loadMyRecords();
    }

    private void guncelleOgretmenAktivite() {
        if (SessionHelper.isParent(this)) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null && !schoolID.isEmpty()) {
            String email = user.getEmail().toLowerCase().trim();

            SharedPreferences sp = getSharedPreferences("app_prefs", MODE_PRIVATE);
            long lastTime = sp.getLong("last_active_ping", 0);
            long now = System.currentTimeMillis();

            // Sadece 30 dakikada bir (1.800.000 ms) Firestore'a istek atar.
            if (now - lastTime > 30 * 60 * 1000) {
                Map<String, Object> data = new HashMap<>();
                data.put("lastActiveAt", FieldValue.serverTimestamp());

                db.collection("Schools").document(schoolID)
                        .collection("Teachers").document(email)
                        .update(data)
                        .addOnSuccessListener(aVoid -> {
                            sp.edit().putLong("last_active_ping", now).apply();
                        });
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (SessionHelper.isParent(this) && SessionHelper.homeIntent(this) != null) {
            startActivity(new Intent(this, ParentActivity.class));
            finish();
            return;
        }

        schoolID = SessionHelper.schoolId(this);

        if (schoolID.isEmpty() || FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(SessionHelper.loginIntent(this));
            finish(); return;
        }

        setContentView(R.layout.activity_main);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        // MobileAds.initialize(...) ve mAdView.loadAd(...) SİLİNDİ
        BannerAdHelper.attach(findViewById(R.id.adContainerMain));
        interstitialAdManager = new InterstitialAdManager();

        tvWelcome = findViewById(R.id.tvWelcome);
        tvLogout = findViewById(R.id.tvLogout);
        tvParentRequests = findViewById(R.id.tvParentRequests);
        setupParentRequestsEntry();
        rvStudents = findViewById(R.id.rvStudentList);
        etSearchNameNo = findViewById(R.id.etSearchNameNo);
        etSearchClass = findViewById(R.id.etSearchClass);
        btnSortOptions = findViewById(R.id.btnSortOptions);

        rvStudents.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StudentAdapter(displayList, student -> {
            interstitialAdManager.showAdIfReady(MainActivity.this);
            Intent intent = new Intent(MainActivity.this, StudentDetailActivity.class);
            intent.putExtra("STUDENT_NO", student.getStudentNo());
            intent.putExtra("STUDENT_NAME", student.getName());
            intent.putExtra("STUDENT_CLASS", student.getStudentClass());
            intent.putExtra("STUDENT_GENDER", student.getGender()); // <-- EKLENDİ
            intent.putExtra("STUDENT_BOLUM", student.getBolum());   // yeni
            startActivity(intent);
        });
        rvStudents.setAdapter(adapter);

        setupSearchAndSort();
        startListeningStudents();
        updateTeacherInfo();

        tvWelcome.setOnClickListener(v -> showChangePasswordDialog());
        tvLogout.setOnClickListener(v -> {
            SessionHelper.logout(this);
            Intent intent = SessionHelper.loginIntent(this);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        checkPlayStoreUpdate();
    }

    private void setupParentRequestsEntry() {
        if (tvParentRequests == null) return;
        if (!SessionHelper.canCreateInviteCode()) {
            tvParentRequests.setVisibility(View.GONE);
            return;
        }
        tvParentRequests.setVisibility(View.VISIBLE);
        tvParentRequests.setOnClickListener(v ->
                startActivity(new Intent(this, ParentRequestsAdminActivity.class)));
        String school = SessionHelper.schoolId(this);
        if (school.isEmpty()) return;
        db.collection("Schools").document(school)
                .collection("ParentRequests")
                .whereEqualTo("status", "pending")
                .addSnapshotListener((snap, error) -> {
                    int count = snap == null ? 0 : snap.size();
                    tvParentRequests.setText(count > 0 ? "Veli Başvuruları (" + count + ")" : "Veli Başvuruları");
                });
    }

    // YENİ METOD: Play Store In-App Update API Kullanımı
    private void checkPlayStoreUpdate() {
        AppUpdateManager manager = AppUpdateManagerFactory.create(this);
        manager.getAppUpdateInfo().addOnSuccessListener(info -> {
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                try {
                    // IMMEDIATE ile öğretmeni tam ekran güncellemeye zorluyoruz
                    manager.startUpdateFlowForResult(info, AppUpdateType.IMMEDIATE, this, 999);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }


    private void loadMyRecords() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null) return;

        String raw = user.getEmail().trim();
        List<String> emails = new ArrayList<>();
        emails.add(raw);
        if (!raw.toLowerCase().equals(raw)) emails.add(raw.toLowerCase());

        db.collection("Schools").document(schoolID).collection("Behaviors")
                .whereIn("teacherEmail", emails)
                .get()
                .addOnSuccessListener(snap -> {
                    myStudentNos.clear();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        String no = d.getString("studentNo");
                        if (no != null) myStudentNos.add(no);
                    }
                    applySearchAndSort();
                })
                .addOnFailureListener(e -> showCustomMessage("Kayıtlar yüklenemedi.", true));
    }



    private void startListeningStudents() {
        if (studentListener != null) studentListener.remove();
        studentListener = db.collection("Schools").document(schoolID).collection("Students")
                .addSnapshotListener((value, error) -> {
                    if (error != null || value == null) return;
                    allStudents.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        Student s = doc.toObject(Student.class);
                        if (s != null) { s.setId(doc.getId()); allStudents.add(s); }
                    }
                    applySearchAndSort();
                });
    }

    private void setupSearchAndSort() {
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applySearchAndSort();
                rvStudents.scrollToPosition(0);
            }
        };
        etSearchNameNo.addTextChangedListener(watcher);
        etSearchClass.addTextChangedListener(watcher);
        btnSortOptions.setOnClickListener(v -> showSortPopup());

        etSearchClass.addTextChangedListener(new TextWatcher() {
            private boolean isUpdating = false;

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (before > count) {
                    isUpdating = true;
                    return;
                }
                isUpdating = false;
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isUpdating) {
                    isUpdating = false;
                    return;
                }

                String input = s.toString();
                if (input.isEmpty()) return;

                isUpdating = true;

                if (input.equals("9")) {
                    s.append("-");
                }
                else if (input.length() == 2 && (input.equals("10") || input.equals("11") || input.equals("12"))) {
                    s.append("-");
                }

                isUpdating = false;
            }
        });
    }

    private void showSortPopup() {
        View popupView = getLayoutInflater().inflate(R.layout.layout_popup_sort, null);
        popupView.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int exactWidth = popupView.getMeasuredWidth();

        PopupWindow popupWindow = new PopupWindow(popupView, exactWidth, LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupWindow.setElevation(12f);

        TextView tvSortName = popupView.findViewById(R.id.sortName);
        TextView tvSortClass = popupView.findViewById(R.id.sortClass);
        TextView tvSortPos = popupView.findViewById(R.id.sortPos);
        TextView tvSortNeg = popupView.findViewById(R.id.sortNeg);
        TextView tvSortMine = popupView.findViewById(R.id.sortMine);

        int blue = Color.parseColor("#1A73E8");

        // Sadece biri mavi olur
        if (onlyMine) {
            tvSortMine.setTextColor(blue);
        } else {
            if (currentSortType == 0) tvSortName.setTextColor(blue);
            else if (currentSortType == 1) tvSortClass.setTextColor(blue);
            else if (currentSortType == 2) tvSortPos.setTextColor(blue);
            else if (currentSortType == 3) tvSortNeg.setTextColor(blue);
        }

        // Diğer seçenekler "Benim Kayıtlarım"ı kapatır
        tvSortName.setOnClickListener(v -> { onlyMine = false; currentSortType = 0; applySearchAndSort(); rvStudents.scrollToPosition(0); popupWindow.dismiss(); });
        tvSortClass.setOnClickListener(v -> { onlyMine = false; currentSortType = 1; applySearchAndSort(); rvStudents.scrollToPosition(0); popupWindow.dismiss(); });
        tvSortPos.setOnClickListener(v -> { onlyMine = false; currentSortType = 2; applySearchAndSort(); rvStudents.scrollToPosition(0); popupWindow.dismiss(); });
        tvSortNeg.setOnClickListener(v -> { onlyMine = false; currentSortType = 3; applySearchAndSort(); rvStudents.scrollToPosition(0); popupWindow.dismiss(); });

        // "Benim Kayıtlarım" diğer sıralamaları kapatır
        tvSortMine.setOnClickListener(v -> {
            onlyMine = !onlyMine;   // tekrar basınca kapanır
            if (onlyMine) {
                currentSortType = 4;   // varsayılan sıralama (en son işlem görenler)
                loadMyRecords();
            } else {
                applySearchAndSort();
            }
            rvStudents.scrollToPosition(0);
            popupWindow.dismiss();
        });

        int xOffset = -exactWidth + btnSortOptions.getWidth();
        popupWindow.showAsDropDown(btnSortOptions, xOffset, 10);
    }

    private void applySearchAndSort() {
        Locale tr = new Locale("tr", "TR");
        String qName = etSearchNameNo.getText().toString().toLowerCase(tr).trim();
        String qClass = etSearchClass.getText().toString().toLowerCase(tr).trim();

        displayList.clear();
        if (allStudents.isEmpty()) {
            adapter.notifyDataSetChanged();
            return;
        }

        List<Student> filtered = new ArrayList<>();
        for (Student s : allStudents) {
            String name = (s.getName() != null) ? s.getName().toLowerCase(tr) : "";
            String no = (s.getStudentNo() != null) ? s.getStudentNo() : "";
            String cls = (s.getStudentClass() != null) ? s.getStudentClass().toLowerCase(tr) : "";

            if (onlyMine && !myStudentNos.contains(no)) continue;
            if ((name.contains(qName) || no.contains(qName)) && cls.contains(qClass)) {
                filtered.add(s);
            }
        }

        Collections.sort(filtered, (s1, s2) -> {
            int p1 = s1.getPositiveCount();
            int p2 = s2.getPositiveCount();
            int n1 = s1.getNegativeCount();
            int n2 = s2.getNegativeCount();

            int result;
            switch (currentSortType) {
                case 0:
                    return s1.getName().compareToIgnoreCase(s2.getName());

                case 1:
                    try {
                        int num1 = Integer.parseInt(s1.getStudentClass().replaceAll("[^0-9]", ""));
                        int num2 = Integer.parseInt(s2.getStudentClass().replaceAll("[^0-9]", ""));
                        if (num1 != num2) return Integer.compare(num1, num2);
                    } catch (Exception ignored) {}

                    result = s1.getStudentClass().compareToIgnoreCase(s2.getStudentClass());
                    if (result == 0) return s1.getName().compareToIgnoreCase(s2.getName());
                    return result;

                case 2:
                    result = Integer.compare(p2, p1);
                    if (result == 0) return s1.getName().compareToIgnoreCase(s2.getName());
                    return result;

                case 3:
                    result = Integer.compare(n2, n1);
                    if (result == 0) return s1.getName().compareToIgnoreCase(s2.getName());
                    return result;

                default:
                    int t1 = p1 + n1;
                    int t2 = p2 + n2;
                    if (t1 != t2) return Integer.compare(t2, t1);
                    return s1.getName().compareToIgnoreCase(s2.getName());
            }
        });

        boolean searching = !qName.isEmpty() || !qClass.isEmpty();
        int limit = searching ? filtered.size() : Math.min(filtered.size(), 20);
        for (int i = 0; i < limit; i++) {
            displayList.add(filtered.get(i));
        }

        adapter.notifyDataSetChanged();
    }

    private void updateTeacherInfo() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            db.collection("Schools").document(schoolID).collection("Teachers").document(user.getEmail())
                    .get().addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed() || tvWelcome == null) return;
                        if (doc.exists()) {
                            String name = doc.getString("name");
                            if (name == null) name = user.getEmail();

                            String prefix = "Hoş Geldiniz, ";
                            String fullText = prefix + name;

                            android.text.SpannableString spannable = new android.text.SpannableString(fullText);

                            spannable.setSpan(
                                    new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                                    prefix.length(),
                                    fullText.length(),
                                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            );

                            spannable.setSpan(
                                    new android.text.style.RelativeSizeSpan(1.2f),
                                    prefix.length(),
                                    fullText.length(),
                                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            );

                            android.util.TypedValue typedValue = new android.util.TypedValue();
                            getTheme().resolveAttribute(android.R.attr.textColorPrimary, typedValue, true);
                            int colorPrimary = typedValue.resourceId != 0
                                    ? androidx.core.content.ContextCompat.getColor(this, typedValue.resourceId)
                                    : typedValue.data;

                            spannable.setSpan(
                                    new android.text.style.ForegroundColorSpan(colorPrimary),
                                    prefix.length(),
                                    fullText.length(),
                                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            );
                            spannable.setSpan(
                                    new android.text.style.UnderlineSpan(),
                                    prefix.length(),
                                    fullText.length(),
                                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            );

                            tvWelcome.setText(spannable);
                        }
                    });
        }
    }

    private void showChangePasswordDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_change_password);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setGravity(android.view.Gravity.CENTER);
        }
        com.google.android.material.textfield.TextInputEditText etCurrentPassword = dialog.findViewById(R.id.etCurrentPassword);
        com.google.android.material.textfield.TextInputEditText etNewPassword = dialog.findViewById(R.id.etNewPassword);
        com.google.android.material.textfield.TextInputEditText etConfirmPassword = dialog.findViewById(R.id.etConfirmPassword);
        TextView tvDemoWarning = dialog.findViewById(R.id.tvDemoPasswordWarning);
        Button btnCancel = dialog.findViewById(R.id.btnCancelPass);
        Button btnUpdate = dialog.findViewById(R.id.btnUpdatePass);

        boolean demo = SessionHelper.isDemoTeacher();
        if (demo) {
            tvDemoWarning.setVisibility(View.VISIBLE);
            etCurrentPassword.setEnabled(false);
            etNewPassword.setEnabled(false);
            etConfirmPassword.setEnabled(false);
            btnUpdate.setEnabled(false);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnUpdate.setOnClickListener(v -> updatePasswordWithReauth(
                dialog,
                etCurrentPassword.getText() == null ? "" : etCurrentPassword.getText().toString(),
                etNewPassword.getText() == null ? "" : etNewPassword.getText().toString(),
                etConfirmPassword.getText() == null ? "" : etConfirmPassword.getText().toString(),
                btnUpdate));
        dialog.show();
    }

    private void updatePasswordWithReauth(android.app.Dialog dialog, String currentPassword, String newPassword,
                                          String confirmPassword, Button btnUpdate) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null) return;

        if (SessionHelper.isDemoTeacher()) {
            showCustomMessage("Demo hesabı üzerinden şifre değiştirme işlemi yapılamaz.", true);
            return;
        }

        String cleanCurrentPassword = currentPassword.trim();
        String cleanNewPassword = newPassword.trim();

        if (cleanCurrentPassword.isEmpty()) {
            showCustomMessage("Lütfen mevcut şifrenizi girin.", true);
            return;
        }
        if (cleanNewPassword.isEmpty()) {
            showCustomMessage("Lütfen yeni şifrenizi girin.", true);
            return;
        }
        if (cleanNewPassword.length() < 6) {
            showCustomMessage("Güvenliğiniz için yeni şifre en az 6 karakter olmalıdır.", true);
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            showCustomMessage("Girdiğiniz yeni şifreler birbiriyle eşleşmiyor.", true);
            return;
        }

        btnUpdate.setEnabled(false);
        com.google.firebase.auth.AuthCredential credential =
                com.google.firebase.auth.EmailAuthProvider.getCredential(user.getEmail(), cleanCurrentPassword);
        user.reauthenticate(credential).addOnCompleteListener(authTask -> {
            if (!authTask.isSuccessful()) {
                btnUpdate.setEnabled(true);
                showCustomMessage("Mevcut şifreniz hatalı. Lütfen kontrol edip tekrar deneyin.", true);
                return;
            }
            user.updatePassword(cleanNewPassword).addOnCompleteListener(updateTask -> {
                btnUpdate.setEnabled(true);
                if (!updateTask.isSuccessful()) {
                    Exception error = updateTask.getException();
                    String detail = error != null && error.getLocalizedMessage() != null
                            ? error.getLocalizedMessage() : "";
                    showCustomMessage("Şifre güncellenemedi: " + detail, true);
                } else {
                    showCustomMessage("Şifreniz başarıyla güncellendi! Artık yeni şifrenizle devam edebilirsiniz.", false);
                    dialog.dismiss();
                }
            });
        });
    }

    private void showCustomMessage(String message, boolean isError) {
        View rootView = findViewById(android.R.id.content);
        Snackbar snackbar = Snackbar.make(rootView, message, Snackbar.LENGTH_LONG);
        if (isError) snackbar.setBackgroundTint(Color.parseColor("#ea4335"));
        else snackbar.setBackgroundTint(Color.parseColor("#34a853"));
        snackbar.setTextColor(Color.WHITE);
        snackbar.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (studentListener != null) studentListener.remove();
    }
}