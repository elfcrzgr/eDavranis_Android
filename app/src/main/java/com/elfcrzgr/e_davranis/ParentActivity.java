package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityOptionsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ParentActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String schoolID = "";
    private String selectedStudentNo = "";
    private String currentPhotoUrl = "";
    private final List<String> studentNos = new ArrayList<>();
    private final List<BehaviorRecord> historyList = new ArrayList<>();

    private Spinner spStudents;
    private View childContent;
    private TextView tvEmptyStudents, tvEmptyHistory;
    private TextView tvName, tvNo, tvClass, tvBolum, tvPos, tvNeg;
    private ImageView ivStudentProfile;
    private HistoryAdapter adapter;
    private ArrayAdapter<String> studentAdapter;

    private ListenerRegistration parentListener;
    private ListenerRegistration statsListener;
    private ListenerRegistration historyListener;
    private final List<ListenerRegistration> alertListeners = new ArrayList<>();
    private final Set<String> knownBehaviorIds = new HashSet<>();
    private final Set<String> primedStudents = new HashSet<>();
    private boolean spinnerReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        schoolID = SessionHelper.schoolId(this);
        if (user == null || schoolID.isEmpty() || !SessionHelper.isParent(this)) {
            startActivity(SessionHelper.loginIntent(this));
            finish();
            return;
        }

        setContentView(R.layout.activity_parent);

        Toolbar toolbar = findViewById(R.id.toolbarParent);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("");
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        ParentPush.start(this);

        spStudents = findViewById(R.id.spParentStudents);
        childContent = findViewById(R.id.parentChildContent);
        tvEmptyStudents = findViewById(R.id.tvEmptyStudents);
        tvEmptyHistory = findViewById(R.id.tvEmptyHistory);
        tvName = findViewById(R.id.tvDetailName);
        tvNo = findViewById(R.id.tvDetailNo);
        tvClass = findViewById(R.id.tvDetailClass);
        tvBolum = findViewById(R.id.tvDetailBolum);
        tvPos = findViewById(R.id.tvPositiveStats);
        tvNeg = findViewById(R.id.tvNegativeStats);
        ivStudentProfile = findViewById(R.id.ivStudentProfile);

        RecyclerView rvHistory = findViewById(R.id.rvHistory);
        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(historyList, "", null, true);
        rvHistory.setAdapter(adapter);

        studentAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>());
        spStudents.setAdapter(studentAdapter);
        spStudents.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!spinnerReady || position < 0 || position >= studentNos.size()) return;
                String chosen = studentNos.get(position);
                if (!chosen.equals(selectedStudentNo)) {
                    selectedStudentNo = chosen;
                    bindStudent(chosen);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        ivStudentProfile.setOnClickListener(v -> {
            if (currentPhotoUrl != null && !currentPhotoUrl.isEmpty()) {
                Intent intent = new Intent(this, PhotoPopupActivity.class);
                intent.putExtra("PHOTO_URL", currentPhotoUrl);
                ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                        this, ivStudentProfile, "profile_transition");
                startActivity(intent, options.toBundle());
            }
        });

        startParentListener();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.parent_menu, menu);
        boolean demo = SessionHelper.isDemoParent();
        menu.findItem(R.id.action_add_child).setVisible(!demo);
        MenuItem deleteItem = menu.findItem(R.id.action_delete_account);
        deleteItem.setVisible(!demo);
        android.text.SpannableString deleteTitle = new android.text.SpannableString("Hesabımı sil");
        deleteTitle.setSpan(new android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor("#D93025")),
                0, deleteTitle.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        deleteItem.setTitle(deleteTitle);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_add_child) {
            askInviteCode();
            return true;
        }
        if (id == R.id.action_delete_account) {
            confirmDeleteAccount();
            return true;
        }
        if (id == R.id.action_logout) {
            logout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void startParentListener() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        if (parentListener != null) parentListener.remove();
        parentListener = db.collection("Schools").document(schoolID)
                .collection("Parents").document(user.getUid())
                .addSnapshotListener((doc, error) -> {
                    studentNos.clear();
                    if (doc != null && doc.exists()) {
                        List<?> raw = (List<?>) doc.get("studentNos");
                        if (raw != null) {
                            for (Object item : raw) {
                                if (item != null) studentNos.add(String.valueOf(item));
                            }
                        }
                    }
                    renderStudents();
                    watchNewBehaviors();
                });
    }

    private void watchNewBehaviors() {
        for (ListenerRegistration listener : alertListeners) listener.remove();
        alertListeners.clear();
        primedStudents.clear();
        knownBehaviorIds.clear();
        for (String studentNo : studentNos) {
            ListenerRegistration listener = db.collection("Schools").document(schoolID)
                    .collection("Behaviors")
                    .whereEqualTo("studentNo", studentNo)
                    .addSnapshotListener((value, error) -> {
                        if (value == null) return;
                        boolean firstLoad = primedStudents.add(studentNo);
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            if (!knownBehaviorIds.add(doc.getId()) || firstLoad) continue;
                            String studentName = doc.getString("studentName");
                            String category = doc.getString("category");
                            String teacher = doc.getString("teacherName");
                            List<String> behaviors = (List<String>) doc.get("behaviors");
                            String detail = behaviors == null ? "" : android.text.TextUtils.join(", ", behaviors);
                            String body = (studentName != null ? studentName : "Öğrenciniz")
                                    + ": " + (category != null ? category : "Davranış")
                                    + (detail.isEmpty() ? "" : " - " + detail)
                                    + (teacher != null && !teacher.isEmpty() ? " (" + teacher + ")" : "");
                            ParentPush.show(this, "E-Davranış", body);
                        }
                    });
            alertListeners.add(listener);
        }
    }

    private void renderStudents() {
        spinnerReady = false;
        List<String> labels = new ArrayList<>();
        for (String no : studentNos) labels.add("No: " + no);
        studentAdapter.clear();
        studentAdapter.addAll(labels);
        studentAdapter.notifyDataSetChanged();

        if (studentNos.isEmpty()) {
            selectedStudentNo = "";
            spStudents.setVisibility(View.GONE);
            childContent.setVisibility(View.GONE);
            tvEmptyStudents.setVisibility(View.VISIBLE);
            stopChildListeners();
            spinnerReady = true;
            return;
        }

        tvEmptyStudents.setVisibility(View.GONE);
        childContent.setVisibility(View.VISIBLE);
        spStudents.setVisibility(studentNos.size() > 1 ? View.VISIBLE : View.GONE);

        if (!studentNos.contains(selectedStudentNo)) {
            selectedStudentNo = studentNos.get(0);
        }
        int index = studentNos.indexOf(selectedStudentNo);
        spStudents.setSelection(Math.max(index, 0));
        spinnerReady = true;
        bindStudent(selectedStudentNo);
    }

    private void bindStudent(String studentNo) {
        stopChildListeners();
        tvNo.setText(studentNo);
        tvName.setText("İsimsiz");
        tvClass.setText("---");
        tvBolum.setText("---");
        tvPos.setText("Toplam: 0");
        tvNeg.setText("Toplam: 0");
        currentPhotoUrl = "";
        ivStudentProfile.setImageResource(android.R.drawable.ic_menu_gallery);

        statsListener = db.collection("Schools").document(schoolID)
                .collection("Students").document(studentNo)
                .addSnapshotListener((snapshot, e) -> {
                    if (e != null || snapshot == null || !snapshot.exists()) return;
                    String name = snapshot.getString("name");
                    tvName.setText(name != null ? name : "İsimsiz");
                    String cls = snapshot.getString("studentClass");
                    tvClass.setText(cls != null ? cls : "---");
                    String bolum = snapshot.getString("bolum");
                    tvBolum.setText(bolum != null && !bolum.isEmpty() ? bolum : "---");
                    long p = snapshot.getLong("positiveCount") != null ? snapshot.getLong("positiveCount") : 0;
                    long n = snapshot.getLong("negativeCount") != null ? snapshot.getLong("negativeCount") : 0;
                    tvPos.setText("Toplam: " + p);
                    tvNeg.setText("Toplam: " + n);
                    currentPhotoUrl = snapshot.getString("photoUrl");
                    if (currentPhotoUrl != null && !currentPhotoUrl.isEmpty() && !isFinishing() && !isDestroyed()) {
                        Glide.with(this).load(currentPhotoUrl).circleCrop().into(ivStudentProfile);
                    }
                });

        historyListener = db.collection("Schools").document(schoolID)
                .collection("Behaviors")
                .whereEqualTo("studentNo", studentNo)
                .addSnapshotListener((value, e) -> {
                    if (value == null) return;
                    historyList.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        BehaviorRecord r = doc.toObject(BehaviorRecord.class);
                        if (r != null) {
                            r.setDocId(doc.getId());
                            historyList.add(r);
                        }
                    }
                    Collections.sort(historyList, (r1, r2) -> Long.compare(r2.getTimestamp(), r1.getTimestamp()));
                    adapter.notifyDataSetChanged();
                    tvEmptyHistory.setVisibility(historyList.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    private void askInviteCode() {
        EditText input = new EditText(this);
        input.setHint("Kod");
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle("Davet kodu")
                .setView(input)
                .setPositiveButton("Ekle", (d, w) -> {
                    String code = input.getText() == null ? "" : input.getText().toString();
                    ParentAccount.redeem(schoolID, code, error -> {
                        if (error != null) showMessage(error);
                    });
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle("Hesabınız kalıcı olarak silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> ParentAccount.deleteParent(schoolID, error -> {
                    if (error != null) showMessage(error);
                    else logout();
                }))
                .setNegativeButton("İptal", null)
                .show();
    }

    private void showMessage(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Uyarı")
                .setMessage(message)
                .setPositiveButton("Tamam", null)
                .show();
    }

    private void logout() {
        SessionHelper.logout(this);
        Intent intent = SessionHelper.loginIntent(this);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void stopChildListeners() {
        if (statsListener != null) {
            statsListener.remove();
            statsListener = null;
        }
        if (historyListener != null) {
            historyListener.remove();
            historyListener = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (parentListener != null) parentListener.remove();
        for (ListenerRegistration listener : alertListeners) listener.remove();
        alertListeners.clear();
        stopChildListeners();
    }
}
