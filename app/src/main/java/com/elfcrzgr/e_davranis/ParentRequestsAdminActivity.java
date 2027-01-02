package com.elfcrzgr.e_davranis;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ParentRequestsAdminActivity extends AppCompatActivity {
    private LinearLayout list;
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
        toolbar.setNavigationOnClickListener(v -> finish());
        list = findViewById(R.id.llParentRequests);
        empty = findViewById(R.id.tvParentRequestsEmpty);
        load();
    }

    private void load() {
        String school = SessionHelper.schoolId(this);
        ParentRequests.loadPending(school, (docs, error) -> {
            if (error != null) {
                list.removeAllViews();
                empty.setVisibility(View.VISIBLE);
                empty.setText(error);
                return;
            }
            ParentRequests.loadStudents(school, (studentDocs, studentError) -> {
                students.clear();
                matches.clear();
                studentsLoaded = studentError == null;
                if (studentError == null) students.addAll(studentDocs);
                list.removeAllViews();
                empty.setVisibility(docs.isEmpty() ? View.VISIBLE : View.GONE);
                empty.setText(studentError == null ? "Onay bekleyen başvuru yok." : studentError);
                for (DocumentSnapshot doc : docs) {
                    if (studentsLoaded) matches.put(doc.getId(), ParentRequests.matchStudent(doc, students));
                    list.addView(card(doc));
                }
            });
        });
    }

    private View card(DocumentSnapshot doc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(28, 24, 28, 24);
        card.setBackgroundColor(0xFFFFFFFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = 16;
        card.setLayoutParams(params);

        String phone = value(doc, "parentPhone");
        card.addView(line(value(doc, "parentName") + "  ·  " + phone));
        card.addView(line(value(doc, "parentEmail")));
        card.addView(line(value(doc, "studentName") + "  ·  " + value(doc, "studentClass")
                + "  ·  No: " + value(doc, "studentNo")));
        card.addView(line(ParentRequests.dateLabel(doc)));
        addMatchBadge(card, doc);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("Ara", v -> dial(phone)));
        actions.addView(button("WhatsApp", v -> whatsapp(doc, phone)));
        actions.addView(button("Onayla", v -> confirmApprove(doc)));
        actions.addView(button("Reddet", v -> askReject(doc)));
        card.addView(actions);
        return card;
    }

    private TextView line(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(0xFF202124);
        view.setTextSize(14);
        view.setPadding(0, 0, 0, 8);
        return view;
    }

    private Button button(String title, View.OnClickListener click) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setOnClickListener(click);
        return button;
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
                + ") adına veli kayıt başvurusu geldi. Bu başvuruyu siz mi yaptınız? (Evet / Hayır)";
        String encoded;
        try {
            encoded = java.net.URLEncoder.encode(message, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException error) {
            encoded = "";
        }
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + digits + "?text=" + encoded)));
    }

    private void addMatchBadge(LinearLayout card, DocumentSnapshot doc) {
        ParentRequests.StudentMatch match = matches.get(doc.getId());
        if (match == null) return;
        TextView badge = new TextView(this);
        badge.setTextSize(13);
        badge.setPadding(0, 0, 0, 8);
        if (match.kind == ParentRequests.StudentMatch.MATCHED) {
            badge.setText("Eşleşti");
            badge.setTextColor(0xFF1E8E3E);
        } else if (match.kind == ParentRequests.StudentMatch.MISMATCH) {
            badge.setText("Uyuşmazlık");
            badge.setTextColor(0xFFE37400);
            card.addView(badge);
            TextView real = line("Sistemde: " + match.realName + " (" + match.realClass + ")");
            real.setTextColor(0xFFE37400);
            card.addView(real);
            return;
        } else {
            badge.setText("Öğrenci bulunamadı");
            badge.setTextColor(0xFFD93025);
        }
        card.addView(badge);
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
        new AlertDialog.Builder(this)
                .setTitle("Başvuru onaylansın mı?")
                .setMessage(message)
                .setPositiveButton("Onayla", (d, w) -> ParentRequests.approve(SessionHelper.schoolId(this), doc, error -> {
                    if (error != null) show(error);
                    else load();
                }))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void askReject(DocumentSnapshot doc) {
        EditText input = new EditText(this);
        input.setHint("İsteğe bağlı gerekçe");
        new AlertDialog.Builder(this)
                .setTitle("Başvuru reddedilsin mi?")
                .setView(input)
                .setPositiveButton("Reddet", (d, w) -> ParentRequests.reject(
                        SessionHelper.schoolId(this), doc, input.getText().toString(), error -> {
                            if (error != null) show(error);
                            else load();
                        }))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private String value(DocumentSnapshot doc, String key) {
        return ParentRequests.fieldText(doc, key);
    }

    private void show(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("Tamam", null).show();
    }
}
