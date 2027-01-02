package com.elfcrzgr.e_davranis;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ParentPush {

    public static final String CHANNEL_ID = "parent_behavior";
    private static final AtomicBoolean deletingAccount = new AtomicBoolean(false);

    private ParentPush() {}

    public static void beginAccountDeletion() {
        deletingAccount.set(true);
    }

    public static void endAccountDeletion() {
        deletingAccount.set(false);
    }

    public static void start(Activity activity) {
        ensureChannel(activity);
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4101);
        }
        saveCurrentToken(activity);
    }

    public static void saveCurrentToken(Context context) {
        if (!SessionHelper.isParent(context)) return;
        FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> saveToken(context, token))
                .addOnFailureListener(error -> {
                    android.util.Log.e("ParentPush", "Bildirim adresi alınamadı", error);
                    toast(context, "Bildirim adresi alınamadı.");
                });
    }

    public static void saveToken(Context context, String token) {
        if (deletingAccount.get()) return;
        if (token == null || token.isEmpty() || !SessionHelper.isParent(context)) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String schoolID = SessionHelper.schoolId(context);
        if (user == null || schoolID.isEmpty()) return;

        Map<String, Object> data = new HashMap<>();
        data.put("fcmToken", token);
        data.put("fcmTokens", FieldValue.arrayUnion(token));
        data.put("platform", "android");
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolID)
                .collection("Parents").document(user.getUid())
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    android.util.Log.d("ParentPush", "Bildirim adresi kaydedildi");
                    String announcedKey = "parentPushAnnouncedToken_" + user.getUid();
                    String lastAnnounced = SessionHelper.prefs(context).getString(announcedKey, "");
                    if (!token.equals(lastAnnounced)) {
                        SessionHelper.prefs(context).edit().putString(announcedKey, token).apply();
                        toast(context, "Bildirim adresi kaydedildi.");
                    }
                })
                .addOnFailureListener(error -> {
                    android.util.Log.e("ParentPush", "Bildirim adresi kaydedilemedi", error);
                    String detail = error.getMessage() != null ? error.getMessage() : "bilinmeyen hata";
                    toast(context, "Bildirim adresi kaydedilemedi: " + detail);
                });
    }

    public static void removeCurrentDeviceToken(Context context, Runnable done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        removeDeviceToken(context, SessionHelper.schoolId(context),
                user != null ? user.getUid() : null, done);
    }

    public static void removeDeviceToken(Context context, String schoolID, String uid, Runnable done) {
        Context app = context.getApplicationContext();
        AtomicBoolean finished = new AtomicBoolean(false);
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable finish = () -> {
            if (!finished.compareAndSet(false, true)) return;
            clearAnnouncedToken(app, uid);
            if (done != null) done.run();
        };
        handler.postDelayed(finish, 4000);

        if (deletingAccount.get() || uid == null || uid.isEmpty() || schoolID == null || schoolID.isEmpty()) {
            finish.run();
            return;
        }

        FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> {
                    if (token == null || token.isEmpty()) {
                        finish.run();
                        return;
                    }
                    com.google.firebase.firestore.DocumentReference parent =
                            FirebaseFirestore.getInstance()
                                    .collection("Schools").document(schoolID)
                                    .collection("Parents").document(uid);
                    parent.get().addOnSuccessListener(doc -> {
                        Map<String, Object> update = new HashMap<>();
                        update.put("fcmTokens", FieldValue.arrayRemove(token));
                        if (doc != null && token.equals(doc.getString("fcmToken"))) {
                            update.put("fcmToken", FieldValue.delete());
                        }
                        parent.update(update).addOnCompleteListener(task -> finish.run());
                    }).addOnFailureListener(error ->
                            parent.update("fcmTokens", FieldValue.arrayRemove(token))
                                    .addOnCompleteListener(task -> finish.run()));
                })
                .addOnFailureListener(error -> finish.run());
    }

    private static void clearAnnouncedToken(Context context, String uid) {
        if (uid == null || uid.isEmpty()) return;
        SessionHelper.prefs(context).edit()
                .remove("parentPushAnnouncedToken_" + uid)
                .apply();
    }

    private static void toast(Context context, String text) {
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        handler.post(() -> android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show());
    }

    public static void show(Context context, String title, String body) {
        ensureChannel(context);
        android.content.Intent intent = new android.content.Intent(context, RootLoginActivity.class);
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
        android.app.PendingIntent pendingIntent = android.app.PendingIntent.getActivity(
                context, 0, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);

        androidx.core.app.NotificationCompat.Builder builder =
                new androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(new androidx.core.app.NotificationCompat.BigTextStyle().bigText(body))
                        .setAutoCancel(true)
                        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(pendingIntent);
        try {
            androidx.core.app.NotificationManagerCompat.from(context)
                    .notify((int) System.currentTimeMillis(), builder.build());
        } catch (SecurityException ignored) {
        }
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Öğrenci davranışları", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Öğretmen yeni davranış kaydı girdiğinde veliye haber verir.");
        manager.createNotificationChannel(channel);
    }
}
