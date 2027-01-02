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

public class ParentRequestsAdminActivity extends AppCompatActivity {
    private LinearLayout list;
    private TextView empty;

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
            list.removeAllViews();
            if (error != null) {
                empty.setVisibility(View.VISIBLE);
                empty.setText(error);
                return;
            }
            empty.setVisibility(docs.isEmpty() ? View.VISIBLE : View.GONE);
            empty.setText("Onay bekleyen başvuru yok.");
            for (DocumentSnapshot doc : docs) list.addView(card(doc));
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

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("Ara", v -> dial(phone)));
        actions.addView(button("WhatsApp", v -> whatsapp(phone)));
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
        if (phone.isEmpty()) return;
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone)));
    }

    private void whatsapp(String phone) {
        String digits = phone.replaceAll("\\D", "");
        if (digits.startsWith("0")) digits = "90" + digits.substring(1);
        if (digits.isEmpty()) return;
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + digits)));
    }

    private void confirmApprove(DocumentSnapshot doc) {
        new AlertDialog.Builder(this)
                .setTitle("Başvuru onaylansın mı?")
                .setMessage(value(doc, "parentName") + " / " + value(doc, "studentName"))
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
        String text = doc.getString(key);
        return text == null ? "" : text;
    }

    private void show(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("Tamam", null).show();
    }
}
