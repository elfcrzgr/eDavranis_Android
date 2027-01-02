package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ParentActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private String schoolID = "";
    private String selectedStudentNo = "";
    private String currentPhotoUrl = "";
    private final List<String> studentNos = new ArrayList<>();
    private final List<BehaviorRecord> historyList = new ArrayList<>();

    private HorizontalScrollView hsvStudents;
    private LinearLayout chipRow;
    private View childContent;
    private View pendingPanel;
    private LinearLayout pendingList;
    private TextView tvPendingTitle, tvPendingSubtitle, btnAnotherRequest;
    private View pendingIconBadge;
    private ImageView ivPendingIcon;
    private TextView tvEmptyStudents, tvEmptyHistory;
    private TextView tvName, tvNo, tvClass, tvBolum, tvPos, tvNeg;
    private ImageView ivStudentProfile;
    private HistoryAdapter adapter;
    private final Map<String, String> studentNames = new HashMap<>();
    private final List<ListenerRegistration> nameListeners = new ArrayList<>();

    private ListenerRegistration parentListener;
    private ListenerRegistration statsListener;
    private ListenerRegistration historyListener;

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
        BannerAdHelper.attach(findViewById(R.id.adContainerParent));

        hsvStudents = findViewById(R.id.hsvParentStudents);
        chipRow = findViewById(R.id.llParentStudentChips);
        childContent = findViewById(R.id.parentChildContent);
        pendingPanel = findViewById(R.id.pendingPanel);
        pendingList = findViewById(R.id.llPendingRequests);
        tvPendingTitle = findViewById(R.id.tvPendingTitle);
        tvPendingSubtitle = findViewById(R.id.tvPendingSubtitle);
        btnAnotherRequest = findViewById(R.id.btnAnotherRequest);
        pendingIconBadge = findViewById(R.id.pendingIconBadge);
        ivPendingIcon = findViewById(R.id.ivPendingIcon);
        tvEmptyStudents = findViewById(R.id.tvEmptyStudents);
        findViewById(R.id.btnRefreshRequests).setOnClickListener(v -> loadPendingRequests());
        btnAnotherRequest.setOnClickListener(v -> openAddStudent());
        findViewById(R.id.btnPendingLogout).setOnClickListener(v -> logout());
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
    protected void onResume() {
        super.onResume();
        if (studentNos.isEmpty() && pendingPanel != null && pendingPanel.getVisibility() == View.VISIBLE) {
            loadPendingRequests();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.parent_menu, menu);
        boolean demo = SessionHelper.isDemoParent();
        menu.findItem(R.id.action_add_child).setVisible(!demo);
        menu.findItem(R.id.action_remove_student).setVisible(!demo && studentNos.size() > 1);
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
            openAddStudent();
            return true;
        }
        if (id == R.id.action_remove_student) {
            confirmRemoveStudent();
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
                });
    }

    private void renderStudents() {
        if (studentNos.isEmpty()) {
            selectedStudentNo = "";
            hsvStudents.setVisibility(View.GONE);
            chipRow.removeAllViews();
            childContent.setVisibility(View.GONE);
            tvEmptyStudents.setVisibility(View.GONE);
            pendingPanel.setVisibility(View.VISIBLE);
            stopChildListeners();
            stopNameListeners();
            invalidateOptionsMenu();
            loadPendingRequests();
            return;
        }

        pendingPanel.setVisibility(View.GONE);
        tvEmptyStudents.setVisibility(View.GONE);
        childContent.setVisibility(View.VISIBLE);
        hsvStudents.setVisibility(studentNos.size() > 1 ? View.VISIBLE : View.GONE);

        if (!studentNos.contains(selectedStudentNo)) {
            selectedStudentNo = studentNos.get(0);
        }
        listenForNames();
        renderChips();
        bindStudent(selectedStudentNo);
        invalidateOptionsMenu();
    }

    private void listenForNames() {
        stopNameListeners();
        for (String studentNo : studentNos) {
            ListenerRegistration listener = db.collection("Schools").document(schoolID)
                    .collection("Students").document(studentNo)
                    .addSnapshotListener((snapshot, error) -> {
                        if (snapshot == null || !snapshot.exists()) return;
                        String name = snapshot.getString("name");
                        studentNames.put(studentNo, name != null ? name : "");
                        renderChips();
                    });
            nameListeners.add(listener);
        }
    }

    private void renderChips() {
        if (chipRow == null) return;
        chipRow.removeAllViews();
        if (studentNos.size() < 2) return;

        View selectedChip = null;
        for (String studentNo : studentNos) {
            View chip = getLayoutInflater().inflate(R.layout.item_parent_student_chip, chipRow, false);
            boolean selected = studentNo.equals(selectedStudentNo);
            String first = firstName(studentNames.get(studentNo));
            TextView initial = chip.findViewById(R.id.tvChipInitial);
            TextView name = chip.findViewById(R.id.tvChipName);
            TextView number = chip.findViewById(R.id.tvChipNo);
            initial.setText(first.substring(0, 1));
            name.setText(first);
            number.setText("No: " + studentNo);
            chip.setTag(studentNo);
            chip.setBackgroundResource(selected
                    ? R.drawable.bg_student_chip_selected
                    : R.drawable.bg_student_chip_unselected);
            chip.setElevation(selected ? 6f : 0f);
            initial.setBackgroundResource(selected
                    ? R.drawable.bg_student_chip_initial_selected
                    : R.drawable.bg_student_chip_initial);
            initial.setTextColor(selected ? 0xFFFFFFFF : 0xFF2E7D32);
            name.setTextColor(selected ? 0xFFFFFFFF : 0xFF202124);
            number.setTextColor(selected ? 0xEBFFFFFF : 0xFF5F6368);
            chip.setOnClickListener(v -> {
                if (studentNo.equals(selectedStudentNo)) return;
                selectedStudentNo = studentNo;
                renderChips();
                chipRow.post(() -> {
                    View chosen = null;
                    for (int i = 0; i < chipRow.getChildCount(); i++) {
                        View child = chipRow.getChildAt(i);
                        if (studentNo.equals(child.getTag())) chosen = child;
                    }
                    if (chosen == null) return;
                    final View chosenChip = chosen;
                    chosenChip.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120)
                            .withEndAction(() -> chosenChip.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                            .start();
                });
                bindStudent(studentNo);
            });
            chipRow.addView(chip);
            if (selected) selectedChip = chip;
        }

        View chipToShow = selectedChip;
        if (chipToShow != null) {
            hsvStudents.post(() -> {
                int target = Math.max(0, chipToShow.getLeft() - hsvStudents.getWidth() / 2 + chipToShow.getWidth() / 2);
                hsvStudents.smoothScrollTo(target, 0);
            });
        }
    }

    private static String firstName(String name) {
        if (name == null) return "Öğrenci";
        String clean = name.trim();
        if (clean.isEmpty()) return "Öğrenci";
        String first = clean.split("\\s+")[0];
        Locale turkish = new Locale("tr", "TR");
        return first.substring(0, 1).toUpperCase(turkish) + first.substring(1).toLowerCase(turkish);
    }

    private void stopNameListeners() {
        for (ListenerRegistration listener : nameListeners) listener.remove();
        nameListeners.clear();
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

    private void openAddStudent() {
        Intent intent = new Intent(this, ParentRequestActivity.class);
        intent.putExtra(ParentRequestActivity.EXTRA_ADD_STUDENT, true);
        startActivity(intent);
    }

    private void loadPendingRequests() {
        if (pendingList == null) return;
        ParentRequests.loadMine(schoolID, (docs, error) -> {
            pendingList.removeAllViews();
            if (error != null) {
                pendingList.addView(pendingLine(error));
                return;
            }
            java.util.List<com.google.firebase.firestore.DocumentSnapshot> visible = new java.util.ArrayList<>();
            boolean hasPending = false;
            boolean hasRejected = false;
            for (com.google.firebase.firestore.DocumentSnapshot doc : docs) {
                String status = doc.getString("status");
                if ("approved".equals(status) && !linkedToRequest(doc)) continue;
                if ("approved".equals(status)) continue;
                visible.add(doc);
                if ("pending".equals(status)) hasPending = true;
                if ("rejected".equals(status)) hasRejected = true;
            }
            updatePendingCopy(hasPending, hasRejected);
            for (com.google.firebase.firestore.DocumentSnapshot doc : visible) {
                pendingList.addView(pendingRequestCard(doc));
            }
        });
    }

    private boolean linkedToRequest(com.google.firebase.firestore.DocumentSnapshot doc) {
        String studentNo = value(doc, "studentNo");
        if (studentNo.isEmpty()) studentNo = value(doc, "requestedStudentNo");
        for (String linked : studentNos) {
            if (ParentRequests.sameStudentKey(linked, studentNo)) return true;
        }
        return false;
    }

    private void updatePendingCopy(boolean hasPending, boolean hasRejected) {
        if (tvPendingTitle == null || tvPendingSubtitle == null) return;
        if (hasPending) {
            tvPendingTitle.setText("Başvurunuz onay bekliyor");
            tvPendingSubtitle.setText("Okul yönetimi onaylayana kadar öğrenci bilgileri gösterilmez.");
            if (btnAnotherRequest != null) btnAnotherRequest.setText("Başka Öğrenci Başvurusu");
            setPendingIcon(R.drawable.bg_status_circle_pending, R.drawable.ic_status_clock);
        } else if (hasRejected) {
            tvPendingTitle.setText("Başvurunuz onaylanmadı");
            tvPendingSubtitle.setText("Bilgilerinizi kontrol edip yeni başvuru gönderebilirsiniz.");
            if (btnAnotherRequest != null) btnAnotherRequest.setText("Öğrenci Başvurusu Yap");
            setPendingIcon(R.drawable.bg_status_circle_rejected, R.drawable.ic_status_alert);
        } else {
            tvPendingTitle.setText("Bağlı öğrenciniz yok");
            tvPendingSubtitle.setText("Yeni bir öğrenci için başvuru gönderebilirsiniz.");
            if (btnAnotherRequest != null) btnAnotherRequest.setText("Öğrenci Başvurusu Yap");
            setPendingIcon(R.drawable.bg_status_circle_empty, R.drawable.ic_status_person);
        }
    }

    private void setPendingIcon(int circle, int icon) {
        if (pendingIconBadge != null) pendingIconBadge.setBackgroundResource(circle);
        if (ivPendingIcon != null) ivPendingIcon.setImageResource(icon);
    }

    private View pendingRequestCard(com.google.firebase.firestore.DocumentSnapshot doc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(12 * getResources().getDisplayMetrics().density);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundResource(R.drawable.bg_parent_request_row);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        card.setLayoutParams(params);

        TextView name = new TextView(this);
        name.setText(value(doc, "studentName"));
        name.setTextColor(0xFF202124);
        name.setTextSize(15);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        card.addView(name);

        TextView meta = new TextView(this);
        meta.setText(value(doc, "studentClass") + "  ·  No: " + value(doc, "studentNo"));
        meta.setTextColor(0xFF5F6368);
        meta.setTextSize(13);
        meta.setPadding(0, 4, 0, 8);
        card.addView(meta);

        boolean rejected = "rejected".equals(doc.getString("status"));
        TextView pill = new TextView(this);
        pill.setText(rejected ? "Reddedildi" : "Onay bekleniyor");
        pill.setTextColor(rejected ? 0xFFDC2626 : 0xFFD97706);
        pill.setTextSize(12);
        pill.setTypeface(pill.getTypeface(), android.graphics.Typeface.BOLD);
        pill.setBackgroundResource(rejected ? R.drawable.bg_status_pill_rejected : R.drawable.bg_status_pill_pending);
        int pillPadH = Math.round(8 * getResources().getDisplayMetrics().density);
        int pillPadV = Math.round(3 * getResources().getDisplayMetrics().density);
        pill.setPadding(pillPadH, pillPadV, pillPadH, pillPadV);
        card.addView(pill);

        String reason = doc.getString("rejectReason");
        if (rejected && reason != null && !reason.isEmpty()) {
            TextView reasonView = new TextView(this);
            reasonView.setText(reason);
            reasonView.setTextColor(0xFFDC2626);
            reasonView.setTextSize(13);
            reasonView.setPadding(0, 8, 0, 0);
            card.addView(reasonView);
        }
        return card;
    }

    private TextView pendingLine(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(0xFF202124);
        view.setTextSize(15);
        view.setPadding(0, 12, 0, 12);
        return view;
    }

    private String value(com.google.firebase.firestore.DocumentSnapshot doc, String key) {
        String text = doc.getString(key);
        return text == null ? "" : text;
    }

    private void confirmRemoveStudent() {
        if (studentNos.size() < 2 || selectedStudentNo.isEmpty()) return;
        String name = studentNames.get(selectedStudentNo);
        if (name == null || name.trim().isEmpty()) name = tvName.getText() == null ? "" : tvName.getText().toString();
        if (name == null || name.trim().isEmpty() || "İsimsiz".equals(name)) name = "Öğrenci";
        String studentNo = selectedStudentNo;
        AppDialog.confirm(this, AppDialog.Tone.DESTRUCTIVE,
                name + " hesabınızdan kaldırılsın mı?",
                "Öğrencinin bilgileri ve bildirimleri bu hesapta artık görünmeyecek. Tekrar eklemek için yeni bir başvuru gerekir.",
                "Kaldır", "Vazgeç", () -> ParentAccount.removeStudent(schoolID, studentNo, error -> {
                    if (error != null) {
                        showMessage(error);
                        return;
                    }
                    studentNos.remove(studentNo);
                    if (!studentNos.isEmpty()) selectedStudentNo = studentNos.get(0);
                    renderStudents();
                }));
    }

    private void confirmDeleteAccount() {
        AppDialog.confirm(this, AppDialog.Tone.DESTRUCTIVE,
                "Hesabınız kalıcı olarak silinsin mi?",
                "Bu işlem geri alınamaz.",
                "Sil", "İptal", this::startDeleteAccount);
    }

    private void startDeleteAccount() {
        ParentAccount.deleteParent(schoolID, error -> {
            if (ParentAccount.REQUIRES_RECENT_LOGIN.equals(error)) {
                askDeletePassword();
            } else if (error != null) {
                showMessage(error);
            } else {
                logout();
            }
        });
    }

    private void askDeletePassword() {
        AppDialog.password(this, (password, dialog, errorView) -> {
            com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            if (user == null || user.getEmail() == null || password.isEmpty()) {
                errorView.setVisibility(View.VISIBLE);
                errorView.setText("Şifre hatalı, lütfen tekrar deneyin.");
                return;
            }
            user.reauthenticate(com.google.firebase.auth.EmailAuthProvider.getCredential(user.getEmail(), password))
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            errorView.setVisibility(View.VISIBLE);
                            errorView.setText("Şifre hatalı, lütfen tekrar deneyin.");
                            return;
                        }
                        dialog.dismiss();
                        startDeleteAccount();
                    });
        });
    }

    private void showMessage(String message) {
        AppDialog.info(this, "Uyarı", message);
    }

    private void logout() {
        SessionHelper.logout(this, () -> {
            if (isFinishing() || isDestroyed()) return;
            Intent intent = SessionHelper.loginIntent(this);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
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
        stopChildListeners();
        stopNameListeners();
    }
}
