package com.elfcrzgr.e_davranis;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

public final class SessionHelper {

    public static final String PREFS = "AppPrefs";
    public static final String KEY_SCHOOL = "schoolID";
    public static final String KEY_EMAIL = "savedEmail";
    public static final String KEY_ROLE = "userRole";
    public static final String ROLE_TEACHER = "teacher";
    public static final String ROLE_PARENT = "parent";
    public static final String DEMO_TEACHER_EMAIL = "demo@edavranis.com";
    public static final String DEMO_PARENT_EMAIL = "demo-veli@edavranis.com";
    public static final String INVITE_ADMIN_EMAIL = "bilisim@bilisim.com";

    private SessionHelper() {}

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String sanitizeSchool(String school) {
        if (school == null) return "";
        return school.toLowerCase(Locale.ROOT).trim().replace("/", "");
    }

    public static String sanitizeInvite(String code) {
        if (code == null) return "";
        return code.toUpperCase(Locale.ROOT).trim().replace("/", "");
    }

    public static String schoolId(Context context) {
        return prefs(context).getString(KEY_SCHOOL, "");
    }

    public static String role(Context context) {
        return prefs(context).getString(KEY_ROLE, ROLE_TEACHER);
    }

    public static boolean isParent(Context context) {
        return ROLE_PARENT.equals(role(context));
    }

    public static void saveSession(Context context, String school, String email, String role) {
        prefs(context).edit()
                .putString(KEY_SCHOOL, school)
                .putString(KEY_EMAIL, email)
                .putString(KEY_ROLE, role)
                .apply();
    }

    public static void setRole(Context context, String role) {
        prefs(context).edit().putString(KEY_ROLE, role).apply();
    }

    public static void clearSession(Context context) {
        prefs(context).edit()
                .putString(KEY_SCHOOL, "")
                .putString(KEY_EMAIL, "")
                .apply();
    }

    public static void logout(Context context) {
        logout(context, null);
    }

    public static void logout(Context context, Runnable after) {
        Runnable finish = () -> {
            FirebaseAuth.getInstance().signOut();
            clearSession(context);
            ParentPush.endAccountDeletion();
            if (after != null) after.run();
        };
        if (isParent(context)) {
            ParentPush.removeCurrentDeviceToken(context, finish);
        } else {
            finish.run();
        }
    }

    public static Intent homeIntent(Context context) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String school = schoolId(context);
        if (user == null || school.isEmpty()) return null;
        if (isParent(context)) {
            return new Intent(context, ParentActivity.class);
        }
        return new Intent(context, MainActivity.class);
    }

    public static Intent loginIntent(Context context) {
        return new Intent(context, RootLoginActivity.class);
    }

    public static boolean isDemoTeacher() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && user.getEmail() != null
                && DEMO_TEACHER_EMAIL.equals(user.getEmail().toLowerCase(Locale.ROOT));
    }

    public static boolean isDemoParent() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && user.getEmail() != null
                && DEMO_PARENT_EMAIL.equals(user.getEmail().toLowerCase(Locale.ROOT));
    }

    public static boolean canCreateInviteCode() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && user.getEmail() != null
                && INVITE_ADMIN_EMAIL.equals(user.getEmail().trim().toLowerCase(Locale.ROOT));
    }
}
