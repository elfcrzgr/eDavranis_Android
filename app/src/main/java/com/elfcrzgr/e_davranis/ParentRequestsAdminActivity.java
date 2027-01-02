package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ParentRequestsAdminActivity extends AppCompatActivity {
    private LinearLayout list;
    private View emptyCard;
    private View scroll;
    private TextView empty;
    private final List<DocumentSnapshot> students = new ArrayList<>();
    private final Map<String, ParentRequests.StudentMatch> matches = new HashMap<>();
    private boolean studentsLoaded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!SessionHelper.canCreateInviteCode()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_parent_requests_admin);
        Toolbar toolbar = findViewById(R.id.toolbarParentRequests);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Veli Başvuruları");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setTitleTextColor(0xFF1F2937);
        boldToolbarTitle(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        list = findViewById(R.id.llParentRequests);
        emptyCard = findViewById(R.id.emptyParentRequests);
        scroll = findViewById(R.id.scrollParentRequests);
        empty = findViewById(R.id.tvParentRequestsEmpty);
        load();
    }

    private void boldToolbarTitle(Toolbar toolbar) {
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            View child = toolbar.getChildAt(i);
            if (child instanceof TextView) {
                ((TextView) child).setTypeface(Typeface.DEFAULT_BOLD);
            }
        }
    }

    private void load() {
        String school = SessionHelper.schoolId(this);
        ParentRequests.loadPending(school, (docs, error) -> {
            if (error != null) {
                list.removeAllViews();
                showEmpty(error);
                return;
            }
            ParentRequests.loadStudents(school, (studentDocs, studentError) -> {
                students.clear();
                matches.clear();
                studentsLoaded = studentError == null;
                if (studentError == null) students.addAll(studentDocs);
                list.removeAllViews();
                if (docs.isEmpty()) {
                    showEmpty(studentError == null ? "Bekleyen veli başvurusu yok." : studentError);
                } else {
                    emptyCard.setVisibility(View.GONE);
                    scroll.setVisibility(View.VISIBLE);
                }
                for (DocumentSnapshot doc : docs) {
                    if (studentsLoaded) matches.put(doc.getId(), ParentRequests.matchStudent(doc, students));
                    list.addView(card(doc));
                }
            });
        });
    }

    private void showEmpty(String text) {
        empty.setText(text);
        emptyCard.setVisibility(View.VISIBLE);
        scroll.setVisibility(View.GONE);
    }

    private View card(DocumentSnapshot doc) {
        View card = getLayoutInflater().inflate(R.layout.item_parent_request_admin, list, false);
        String phone = value(doc, "parentPhone");
        ((TextView) card.findViewById(R.id.tvAdminParentName)).setText(value(doc, "parentName"));
        ((TextView) card.findViewById(R.id.tvAdminStudentInfo)).setText(
                value(doc, "studentName") + "  •  " + value(doc, "studentClass")
                        + "  •  No: " + value(doc, "studentNo"));
        String shownPhone = PhoneFormat.display(phone);
        ((TextView) card.findViewById(R.id.tvAdminParentPhone)).setText(shownPhone.isEmpty() ? phone : shownPhone);
        ((TextView) card.findViewById(R.id.tvAdminParentEmail)).setText(value(doc, "parentEmail"));
        ((TextView) card.findViewById(R.id.tvAdminRequestDate)).setText(ParentRequests.dateLabel(doc));
        bindMatch(card, doc);

        card.findViewById(R.id.btnAdminCall).setOnClickListener(v -> dial(phone));
        card.findViewById(R.id.btnAdminWhatsApp).setOnClickListener(v -> whatsapp(doc, phone));
        MaterialButton approve = card.findViewById(R.id.btnAdminApprove);
        ParentRequests.StudentMatch match = matches.get(doc.getId());
        boolean missing = match != null && match.kind == ParentRequests.StudentMatch.MISSING;
        approve.setEnabled(!missing);
        approve.setBackgroundTintList(ColorStateList.valueOf(missing ? 0xFFCBD5E1 : 0xFF66BB6A));
        approve.setOnClickListener(v -> confirmApprove(doc));
        card.findViewById(R.id.btnAdminReject).setOnClickListener(v -> askReject(doc));
        return card;
    }

    private void bindMatch(View card, DocumentSnapshot doc) {
        ParentRequests.StudentMatch match = matches.get(doc.getId());
        TextView badge = card.findViewById(R.id.tvAdminMatchBadge);
        TextView detail = card.findViewById(R.id.tvAdminMatchDetail);
        if (match == null) {
            badge.setVisibility(View.GONE);
            detail.setVisibility(View.GONE);
            return;
        }
        badge.setVisibility(View.VISIBLE);
        if (match.kind == ParentRequests.StudentMatch.MATCHED) {
            badge.setText("Eşleşti");
            badge.setTextColor(0xFF15803D);
            badge.setBackgroundResource(R.drawable.bg_admin_pill_matched);
            detail.setVisibility(View.GONE);
        } else if (match.kind == ParentRequests.StudentMatch.MISMATCH) {
            badge.setText("Uyuşmazlık");
            badge.setTextColor(0xFFB45309);
            badge.setBackgroundResource(R.drawable.bg_admin_pill_mismatch);
            detail.setVisibility(View.VISIBLE);
            detail.setTextColor(0xFFB45309);
            detail.setText("Sistemde: " + match.realName + " (" + match.realClass + ")");
        } else {
            badge.setText("Öğrenci Bulunamadı");
            badge.setTextColor(0xFFB91C1C);
            badge.setBackgroundResource(R.drawable.bg_admin_pill_missing);
            detail.setVisibility(View.VISIBLE);
            detail.setTextColor(0xFFB91C1C);
            detail.setText("Bu numarada kayıtlı öğrenci bulunamadı.");
        }
    }

    private void dial(String phone) {
        String digits = PhoneFormat.digits(phone);
        if (digits.isEmpty()) return;
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits)));
    }

    private void whatsapp(DocumentSnapshot doc, String phone) {
        String digits = PhoneFormat.whatsappDigits(phone);
        if (digits.isEmpty()) return;
        ParentRequests.StudentMatch match = matches.get(doc.getId());
        String studentName = match != null && !match.realName.isEmpty() ? match.realName : value(doc, "studentName");
        String studentNo = value(doc, "studentNo");
        String message = "Merhaba, eDavranış uygulaması için " + studentName + " (" + studentNo
                + ") adına veli kayıt başvurusu geldi. Bu başvuruyu siz mi yaptınız? Lütfen yalnızca *EVET* veya *HAYIR* yazarak yanıt veriniz.";
        String encoded;
        try {
            encoded = java.net.URLEncoder.encode(message, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException error) {
            encoded = "";
        }
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + digits + "?text=" + encoded)));
    }

    private void confirmApprove(DocumentSnapshot doc) {
        if (!studentsLoaded) {
            show("Öğrenci kayıtları yüklenemedi. Onaylamadan önce tekrar deneyin.");
            return;
        }
        ParentRequests.StudentMatch match = matches.get(doc.getId());
        if (match == null || match.kind == ParentRequests.StudentMatch.MISSING) {
            show("Bu numarada kayıtlı öğrenci bulunamadı. Başvuruyu reddedebilirsiniz.");
            return;
        }
        String message = value(doc, "parentName") + " / " + value(doc, "studentName");
        if (match.kind == ParentRequests.StudentMatch.MISMATCH) {
            message = "Başvurudaki bilgi sistemdeki kayıtla uyuşmuyor.\n\n"
                    + "Sistemde: " + match.realName + " (" + match.realClass + ")\n"
                    + "Başvuruda: " + value(doc, "studentName") + " (" + value(doc, "studentClass") + ")\n\n"
                    + "Yine de onaylamak istiyor musunuz?";
        }
        AppDialog.confirm(this, AppDialog.Tone.WARNING, "Başvuru onaylansın mı?", message,
                "Onayla", "Vazgeç", () -> ParentRequests.approve(SessionHelper.schoolId(this), doc, error -> {
                    if (error != null) show(error);
                    else load();
                }));
    }

    private void askReject(DocumentSnapshot doc) {
        AppDialog.confirmText(this, "Başvuru reddedilsin mi?", "İsteğe bağlı gerekçe yazabilirsiniz.",
                "İsteğe bağlı gerekçe", reason -> ParentRequests.reject(
                        SessionHelper.schoolId(this), doc, reason, error -> {
                            if (error != null) show(error);
                            else load();
                        }));
    }

    private String value(DocumentSnapshot doc, String key) {
        return ParentRequests.fieldText(doc, key);
    }

    private void show(String message) {
        AppDialog.info(this, "Uyarı", message);
    }
}
