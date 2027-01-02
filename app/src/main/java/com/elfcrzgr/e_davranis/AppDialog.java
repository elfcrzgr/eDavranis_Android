package com.elfcrzgr.e_davranis;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

final class AppDialog {
    enum Tone { SUCCESS, WARNING, DESTRUCTIVE, INFO }

    interface Confirm {
        void onConfirm();
    }

    interface PasswordConfirm {
        void onPassword(String password, Dialog dialog, TextView errorView);
    }

    interface TextConfirm {
        void onText(String text);
    }

    private AppDialog() {}

    static void info(Context context, String title, String message) {
        show(context, Tone.INFO, title, message, "Tamam", null, false, null, null);
    }

    static void success(Context context, String title, String message, Confirm confirm) {
        show(context, Tone.SUCCESS, title, message, "Tamam", null, false, confirm, null);
    }

    static void confirm(Context context, Tone tone, String title, String message,
                        String primary, String secondary, Confirm confirm) {
        show(context, tone, title, message, primary, secondary, false, confirm, null);
    }

    static void confirmText(Context context, String title, String message, String hint, TextConfirm confirm) {
        Dialog dialog = base(context);
        bind(dialog, Tone.WARNING, title, message, "Reddet", "Vazgeç", true, hint);
        EditText input = dialog.findViewById(R.id.etDialogInput);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        dialog.findViewById(R.id.btnDialogPrimary).setOnClickListener(v -> {
            String text = input.getText() == null ? "" : input.getText().toString();
            dialog.dismiss();
            confirm.onText(text);
        });
        dialog.show();
    }

    static void password(Context context, PasswordConfirm confirm) {
        Dialog dialog = base(context);
        bind(dialog, Tone.WARNING, "Güvenlik Doğrulaması",
                "Hesabınızı silmek için şifrenizi girin", "Doğrula", "Vazgeç", true, "Şifre");
        EditText input = dialog.findViewById(R.id.etDialogInput);
        TextView error = dialog.findViewById(R.id.tvDialogError);
        dialog.findViewById(R.id.btnDialogPrimary).setOnClickListener(v -> {
            String password = input.getText() == null ? "" : input.getText().toString();
            confirm.onPassword(password, dialog, error);
        });
        dialog.show();
    }

    private static void show(Context context, Tone tone, String title, String message,
                             String primary, String secondary, boolean input, Confirm confirm, TextConfirm unused) {
        Dialog dialog = base(context);
        bind(dialog, tone, title, message, primary, secondary, input, null);
        dialog.findViewById(R.id.btnDialogPrimary).setOnClickListener(v -> {
            dialog.dismiss();
            if (confirm != null) confirm.onConfirm();
        });
        dialog.show();
    }

    private static Dialog base(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_app_card);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setGravity(android.view.Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(false);
        return dialog;
    }

    private static void bind(Dialog dialog, Tone tone, String title, String message,
                             String primary, String secondary, boolean input, String hint) {
        TextView titleView = dialog.findViewById(R.id.tvDialogTitle);
        TextView messageView = dialog.findViewById(R.id.tvDialogMessage);
        TextView icon = dialog.findViewById(R.id.tvDialogIcon);
        FrameLayout badge = dialog.findViewById(R.id.dialogIconBadge);
        MaterialButton primaryButton = dialog.findViewById(R.id.btnDialogPrimary);
        MaterialButton secondaryButton = dialog.findViewById(R.id.btnDialogSecondary);
        EditText inputView = dialog.findViewById(R.id.etDialogInput);

        titleView.setText(title);
        if (message == null || message.isEmpty()) {
            messageView.setVisibility(View.GONE);
        } else {
            messageView.setVisibility(View.VISIBLE);
            messageView.setText(message);
        }
        primaryButton.setText(primary);
        if (secondary == null) {
            secondaryButton.setVisibility(View.GONE);
        } else {
            secondaryButton.setVisibility(View.VISIBLE);
            secondaryButton.setText(secondary);
            secondaryButton.setOnClickListener(v -> dialog.dismiss());
        }
        inputView.setVisibility(input ? View.VISIBLE : View.GONE);
        if (hint != null) inputView.setHint(hint);

        if (tone == Tone.DESTRUCTIVE) {
            badge.setBackgroundResource(R.drawable.bg_status_circle_rejected);
            icon.setText("!");
            icon.setTextColor(0xFFDC2626);
            primaryButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));
        } else if (tone == Tone.WARNING) {
            badge.setBackgroundResource(R.drawable.bg_status_circle_pending);
            icon.setText("!");
            icon.setTextColor(0xFFD97706);
            primaryButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF66BB6A));
        } else if (tone == Tone.SUCCESS) {
            badge.setBackgroundResource(R.drawable.bg_status_circle_empty);
            icon.setText("✓");
            icon.setTextColor(0xFF16A34A);
            primaryButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF66BB6A));
        } else {
            badge.setBackgroundResource(R.drawable.bg_student_chip_initial);
            icon.setText("i");
            icon.setTextColor(0xFF2563EB);
            primaryButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF66BB6A));
        }
    }
}
