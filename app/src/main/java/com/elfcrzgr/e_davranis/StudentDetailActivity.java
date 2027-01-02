package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityOptionsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;

public class StudentDetailActivity extends AppCompatActivity implements HistoryAdapter.OnActionCallback {

    private TextView tvName, tvNo, tvClass, tvNeg, tvPos, tvBolum;
    private ImageView ivStudentProfile;
    private RecyclerView rvHistory;
    private HistoryAdapter adapter;
    private List<BehaviorRecord> historyList = new ArrayList<>();
    private FirebaseFirestore db = FirebaseFirestore.getInstance();
    private FirebaseAuth mAuth = FirebaseAuth.getInstance();
    private String studentNoStr = "", currentCategory = "", schoolID = "";
    private String currentPhotoUrl = "";
    private String studentGender = "E";


    private ListenerRegistration statsListener;
    private ListenerRegistration historyListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_detail);

        BannerAdHelper.attach(findViewById(R.id.adContainerDetail));

        schoolID = SessionHelper.schoolId(this);

        Toolbar toolbar = findViewById(R.id.toolbarDetail);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvName = findViewById(R.id.tvDetailName);
        tvNo = findViewById(R.id.tvDetailNo);
        tvClass = findViewById(R.id.tvDetailClass);
        tvNeg = findViewById(R.id.tvNegativeStats);
        tvPos = findViewById(R.id.tvPositiveStats);
        rvHistory = findViewById(R.id.rvHistory);
        ivStudentProfile = findViewById(R.id.ivStudentProfile);

        studentNoStr = getIntent().getStringExtra("STUDENT_NO");
        if (studentNoStr == null) studentNoStr = "";
        studentGender = getIntent().getStringExtra("STUDENT_GENDER"); // <-- INTENT'TEN ALINDI
        if (studentGender == null) studentGender = "E";

        tvName.setText(getIntent().getStringExtra("STUDENT_NAME"));
        tvNo.setText(studentNoStr);
        tvClass.setText(getIntent().getStringExtra("STUDENT_CLASS"));

        tvBolum = findViewById(R.id.tvDetailBolum);
        String bolum = getIntent().getStringExtra("STUDENT_BOLUM");
        tvBolum.setText(bolum != null ? bolum : "");

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(historyList, mAuth.getCurrentUser().getEmail(), this);
        rvHistory.setAdapter(adapter);

        ivStudentProfile.setOnClickListener(v -> {
            if (currentPhotoUrl != null && !currentPhotoUrl.isEmpty()) {
                Intent intent = new Intent(StudentDetailActivity.this, PhotoPopupActivity.class);
                intent.putExtra("PHOTO_URL", currentPhotoUrl);
                ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                        StudentDetailActivity.this, ivStudentProfile, "profile_transition");
                startActivity(intent, options.toBundle());
            }
        });

        observeStudentStats();
        fetchRealtimeHistory();
        loadLinkedParents();

        findViewById(R.id.btnInputInfo).setOnClickListener(v -> openSheet(null));
    }

    private void loadLinkedParents() {
        LinearLayout box = findViewById(R.id.llAdminParents);
        if (box == null || !SessionHelper.canCreateInviteCode()) return;
        box.setVisibility(View.VISIBLE);
        ParentRequests.loadLinkedParents(schoolID, studentNoStr, (docs, error) -> {
            box.removeAllViews();
            TextView title = new TextView(this);
            title.setText("Bağlı veliler");
            title.setTextColor(0xFF202124);
            title.setTextSize(16);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            box.addView(title);
            if (error != null) {
                TextView err = new TextView(this);
                err.setText(error);
                box.addView(err);
                return;
            }
            if (docs.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("Bu öğrenciye bağlı veli yok.");
                empty.setTextColor(0xFF5F6368);
                box.addView(empty);
                return;
            }
            for (DocumentSnapshot doc : docs) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, 12, 0, 8);
                TextView info = new TextView(this);
                String approvedBy = doc.getString("approvedBy");
                com.google.firebase.Timestamp approvedAt = doc.getTimestamp("approvedAt");
                String when = approvedAt == null ? "" : android.text.format.DateFormat.format("dd.MM.yyyy HH:mm", approvedAt.toDate()).toString();
                info.setText(text(doc, "parentName") + "\n" + text(doc, "parentPhone") + "\n"
                        + text(doc, "email") + "\nOnaylayan: " + (approvedBy == null ? "-" : approvedBy)
                        + (when.isEmpty() ? "" : " · " + when));
                info.setTextColor(0xFF202124);
                Button remove = new Button(this);
                remove.setText("Kaldır");
                remove.setAllCaps(false);
                String parentUid = doc.getId();
                String parentName = text(doc, "parentName");
                remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Veli kaldırılsın mı?")
                        .setMessage((parentName.isEmpty() ? "Bu veli" : parentName) + " bu öğrenciden kaldırılacak.")
                        .setPositiveButton("Kaldır", (d, w) -> ParentRequests.unlink(schoolID, parentUid, studentNoStr, unlinkError -> {
                            if (unlinkError != null) {
                                new AlertDialog.Builder(this).setMessage(unlinkError).setPositiveButton("Tamam", null).show();
                            } else {
                                loadLinkedParents();
                            }
                        }))
                        .setNegativeButton("Vazgeç", null)
                        .show());
                row.addView(info);
                row.addView(remove);
                box.addView(row);
            }
        });
    }

    private String text(DocumentSnapshot doc, String key) {
        String value = doc.getString(key);
        return value == null ? "" : value;
    }

    private void observeStudentStats() {
        if (schoolID.isEmpty() || studentNoStr.isEmpty()) return;
        statsListener = db.collection("Schools").document(schoolID).collection("Students").document(studentNoStr)
                .addSnapshotListener((snapshot, e) -> {
                    if (e != null || snapshot == null || !snapshot.exists()) return;
                    currentPhotoUrl = snapshot.getString("photoUrl");
                    String bolumDb = snapshot.getString("bolum");
                    if (bolumDb != null && !bolumDb.isEmpty()) tvBolum.setText(bolumDb);
                    long p = snapshot.getLong("positiveCount") != null ? snapshot.getLong("positiveCount") : 0;
                    long n = snapshot.getLong("negativeCount") != null ? snapshot.getLong("negativeCount") : 0;
                    tvPos.setText("Toplam: " + p);
                    tvNeg.setText("Toplam: " + n);

                    if (currentPhotoUrl != null && !currentPhotoUrl.isEmpty()) {
                        if (!isFinishing() && !isDestroyed()) {
                            Glide.with(this).load(currentPhotoUrl).circleCrop().into(ivStudentProfile);
                        }
                    }
                });
    }

    private void fetchRealtimeHistory() {
        historyListener = db.collection("Schools").document(schoolID).collection("Behaviors")
                .whereEqualTo("studentNo", studentNoStr)
                .addSnapshotListener((value, e) -> {
                    if (value == null) return;
                    historyList.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        BehaviorRecord r = doc.toObject(BehaviorRecord.class);
                        if (r != null) { r.setDocId(doc.getId()); historyList.add(r); }
                    }
                    Collections.sort(historyList, (r1, r2) -> Long.compare(r2.getTimestamp(), r1.getTimestamp()));
                    adapter.notifyDataSetChanged();
                });
    }

    @Override
    public void onUpdate(BehaviorRecord record) {
        openSheet(record);
    }

    @Override
    public void onDelete(BehaviorRecord r) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_delete_confirm, null);
        builder.setView(dialogView);
        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);

        dialogView.findViewById(R.id.btnCancelDelete).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btnConfirmDelete).setOnClickListener(v -> {
            db.collection("Schools").document(schoolID).collection("Behaviors").document(r.getDocId()).delete()
                    .addOnSuccessListener(a -> { recalculateAndSyncStudent(studentNoStr); dialog.dismiss(); });
        });
        dialog.show();
    }

    // --- YENİLENEN KAYIT VE SENKRONİZASYON BÖLÜMÜ ---
    private void openSheet(BehaviorRecord updateData) {
        BottomSheetDialog d = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.layout_behavior_input, null);
        d.setContentView(v);
        LinearLayout container = v.findViewById(R.id.llOptionsContainer);

        if (updateData != null) {
            currentCategory = updateData.getCategory();
            refreshOptions(container, currentCategory, updateData);
        }

        v.findViewById(R.id.btnCategoryPositive).setOnClickListener(view -> { currentCategory = "Olumlu"; refreshOptions(container, "Olumlu", null); });
        v.findViewById(R.id.btnCategoryNegative).setOnClickListener(view -> { currentCategory = "Olumsuz"; refreshOptions(container, "Olumsuz", null); });

        v.findViewById(R.id.btnApply).setOnClickListener(view -> {
            List<String> selected = new ArrayList<>();
            CheckBox cbOtherRef = null;
            EditText etOtherRef = null;

            // Container içindeki standart seçenekleri, Diğer seçeneğini ve Metin kutusunu ayrıştırıyoruz
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                if (child instanceof MaterialCardView) {
                    CheckBox cb = (CheckBox) ((MaterialCardView) child).getChildAt(0);
                    if ("Diğer".equals(cb.getText().toString())) {
                        cbOtherRef = cb;
                    } else if (cb.isChecked()) {
                        selected.add(cb.getText().toString());
                    }
                } else if (child instanceof EditText) {
                    etOtherRef = (EditText) child;
                }
            }

            // "Diğer" seçilmişse içindeki özel notu alıyoruz
            if (cbOtherRef != null && cbOtherRef.isChecked() && etOtherRef != null) {
                String customText = etOtherRef.getText().toString().trim();
                if (customText.isEmpty()) {
                    Toast.makeText(this, "Lütfen 'Diğer' seçeneği için kısa bir açıklama girin.", Toast.LENGTH_SHORT).show();
                    return; // Açıklama boşsa kaydetmeyi durdur
                }
                selected.add(customText);
            }

            if (!selected.isEmpty()) {
                saveToFirebase(selected, d, updateData != null ? updateData.getDocId() : null);
            } else {
                Toast.makeText(this, "Lütfen en az bir davranış seçin.", Toast.LENGTH_SHORT).show();
            }
        });
        d.show();
    }

    private void refreshOptions(LinearLayout container, String category, BehaviorRecord updateData) {
        container.removeAllViews();

        List<String> currentOptions = new ArrayList<>();

        if ("Olumlu".equals(category)) {
            currentOptions.addAll(Arrays.asList(
                    "Derse zamanında gelme",
                    "Ders araç gereçlerini eksiksiz getirme",
                    "Derse aktif katılım ve özen",
                    "Atölye / sınıf kurallarına uyma",
                    "İş sağlığı ve güvenliği kurallarına uyma",
                    "Arkadaşları ve çevreyle olumlu iletişim",
                    "Sosyal ve eğitsel faaliyetlere katılım"
            ));
        } else {
            boolean isFemale = studentGender.equalsIgnoreCase("K");

            // Tüm olumsuz seçenekler
            List<String> allNegatives = Arrays.asList(
                    "Ders araç gereci getirmeme",
                    "Önlük getirmeme",
                    "Kılık kıyafet kurallarına uymama",
                    "Derse geç kalma",
                    "İzinsiz cep telefonu kullanımı",
                    "Dersin / atölyenin huzurunu bozma",
                    "Derste uyuma / ilgisizlik",
                    "Saygısızca tutum ve davranış",
                    "Akran zorbalığı",
                    "Kopya çekme",
                    "Makyaj",
                    "Takı / Aksesuar",
                    "Sakal / Tıraşsız"
            );

            for (String opt : allNegatives) {
                if (isFemale) {
                    if (!opt.equals("Sakal / Tıraşsız")) {
                        currentOptions.add(opt);
                    }
                } else {
                    if (!opt.equals("Makyaj") && !opt.equals("Takı / Aksesuar")) {
                        currentOptions.add(opt);
                    }
                }
            }
        }

        String customBehaviorStr = "";

        // Güncelleme modundaysak ve standart listede olmayan bir kayıt varsa "Diğer" açıklamasına ata
        if (updateData != null && updateData.getBehaviors() != null) {
            for (String b : updateData.getBehaviors()) {
                if (!currentOptions.contains(b)) {
                    customBehaviorStr = b;
                    break;
                }
            }
        }

        // 1. CheckBox'ları Dinamik Ekle
        for (String s : currentOptions) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.setMargins(0, 10, 0, 10);
            card.setLayoutParams(p);
            card.setRadius(20f);
            CheckBox cb = new CheckBox(this);
            cb.setText(s);
            cb.setPadding(30, 30, 30, 30);
            if (updateData != null && updateData.getBehaviors() != null && updateData.getBehaviors().contains(s)) {
                cb.setChecked(true);
            }
            card.addView(cb);
            container.addView(card);
        }

        // 2. "Diğer" CheckBox'ını Ekle
        MaterialCardView cardOther = new MaterialCardView(this);
        LinearLayout.LayoutParams pOther = new LinearLayout.LayoutParams(-1, -2);
        pOther.setMargins(0, 10, 0, 10);
        cardOther.setLayoutParams(pOther);
        cardOther.setRadius(20f);
        CheckBox cbOther = new CheckBox(this);
        cbOther.setText("Diğer");
        cbOther.setPadding(30, 30, 30, 30);
        cardOther.addView(cbOther);
        container.addView(cardOther);

        // 3. Açıklama Kutusunu (EditText) Ekle
        EditText etOther = new EditText(this);
        LinearLayout.LayoutParams pEt = new LinearLayout.LayoutParams(-1, -2);
        pEt.setMargins(20, 0, 20, 30);
        etOther.setLayoutParams(pEt);
        etOther.setHint("Kısaca açıklayınız...");
        etOther.setBackgroundResource(android.R.drawable.edit_text);
        etOther.setPadding(30, 30, 30, 30);
        etOther.setMinLines(2);
        etOther.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        etOther.setTextColor(android.graphics.Color.BLACK);
        etOther.setHintTextColor(android.graphics.Color.DKGRAY);
        etOther.setVisibility(View.GONE);
        container.addView(etOther);

        if (!customBehaviorStr.isEmpty()) {
            cbOther.setChecked(true);
            etOther.setText(customBehaviorStr);
            etOther.setVisibility(View.VISIBLE);
        }

        cbOther.setOnCheckedChangeListener((buttonView, isChecked) -> {
            etOther.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (isChecked) {
                etOther.requestFocus();
            } else {
                etOther.setText("");
            }
        });
    }

    private void saveToFirebase(List<String> selected, BottomSheetDialog d, String updateId) {
        String email = mAuth.getCurrentUser().getEmail();
        db.collection("Schools").document(schoolID).collection("Teachers").document(email).get().addOnSuccessListener(doc -> {
            String name = (doc.exists() && doc.getString("name") != null) ? doc.getString("name") : email;
            BehaviorRecord r = new BehaviorRecord(studentNoStr, tvName.getText().toString(), currentCategory, selected, "", System.currentTimeMillis(), name, email);
            if (updateId != null) {
                db.collection("Schools").document(schoolID).collection("Behaviors").document(updateId).set(r).addOnSuccessListener(v -> { recalculateAndSyncStudent(studentNoStr); d.dismiss(); });
            } else {
                db.collection("Schools").document(schoolID).collection("Behaviors").add(r).addOnSuccessListener(v -> { recalculateAndSyncStudent(studentNoStr); d.dismiss(); });
            }
        });
    }

    private void recalculateAndSyncStudent(String stuNo) {
        db.collection("Schools").document(schoolID).collection("Behaviors").whereEqualTo("studentNo", stuNo).get()
                .addOnSuccessListener(snap -> {
                    int p = 0; int n = 0; Map<String, Integer> reasons = new HashMap<>();
                    for (DocumentSnapshot doc : snap) {
                        BehaviorRecord r = doc.toObject(BehaviorRecord.class);
                        if (r != null) {
                            if ("Olumlu".equals(r.getCategory())) p += r.getBehaviors().size();
                            else { n += r.getBehaviors().size(); for (String b : r.getBehaviors()) reasons.put(b, reasons.getOrDefault(b, 0) + 1); }
                        }
                    }
                    db.collection("Schools").document(schoolID).collection("Students").document(stuNo).update("positiveCount", p, "negativeCount", n, "negativeReasons", reasons);
                });
    }

    @Override public boolean onSupportNavigateUp() { finish(); return true; }
    @Override protected void onDestroy() { super.onDestroy(); if (statsListener != null) statsListener.remove(); if (historyListener != null) historyListener.remove(); }
}