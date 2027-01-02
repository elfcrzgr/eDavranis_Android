package com.elfcrzgr.e_davranis;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public final class ParentAccount {

    public interface Callback {
        void onDone(String errorMessage);
    }

    private ParentAccount() {}

    public static void redeem(String schoolId, String code, Callback done) {
        String clean = SessionHelper.sanitizeInvite(code);
        String invalid = "Davet kodu geçersiz, kullanılmış veya süresi dolmuş.";
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (clean.isEmpty() || schoolId == null || schoolId.isEmpty() || user == null) {
            done.onDone(invalid);
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference school = db.collection("Schools").document(schoolId);
        DocumentReference codeRef = school.collection("InviteCodes").document(clean);

        codeRef.get(Source.SERVER).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null) {
                done.onDone(invalid);
                return;
            }
            String studentNo = task.getResult().getString("studentNo");
            if (studentNo == null) {
                done.onDone(invalid);
                return;
            }

            Map<String, Object> parentData = new HashMap<>();
            parentData.put("email", user.getEmail() != null ? user.getEmail() : "");
            parentData.put("studentNos", FieldValue.arrayUnion(studentNo));
            parentData.put("lastCode", clean);

            WriteBatch batch = db.batch();
            batch.set(school.collection("Parents").document(user.getUid()), parentData,
                    com.google.firebase.firestore.SetOptions.merge());
            batch.update(codeRef, "usedBy", user.getUid());
            batch.commit().addOnCompleteListener(commit ->
                    done.onDone(commit.isSuccessful() ? null : invalid));
        });
    }

    public static void removeStudent(String schoolId, String studentNo, Callback done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (schoolId == null || schoolId.isEmpty() || studentNo == null || studentNo.isEmpty() || user == null) {
            done.onDone("Öğrenci kaldırılamadı.");
            return;
        }

        java.util.List<Object> values = new java.util.ArrayList<>();
        values.add(studentNo);
        if (studentNo.matches("\\d+")) {
            try {
                long number = Long.parseLong(studentNo);
                values.add(number);
                if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
                    values.add((int) number);
                }
            } catch (NumberFormatException ignored) {
            }
        }

        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("Parents").document(user.getUid())
                .update("studentNos", FieldValue.arrayRemove(values.toArray()))
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        done.onDone(null);
                    } else {
                        Exception error = task.getException();
                        done.onDone(error != null && error.getMessage() != null
                                ? error.getMessage()
                                : "Öğrenci kaldırılamadı.");
                    }
                });
    }

    static final String REQUIRES_RECENT_LOGIN = "REQUIRES_RECENT_LOGIN";

    public static void deleteParent(String schoolId, Callback done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (schoolId == null || schoolId.isEmpty() || user == null || user.getEmail() == null) {
            done.onDone("Oturum bulunamadı.");
            return;
        }

        String email = user.getEmail();
        String uid = user.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("Schools").document(schoolId)
                .collection("Parents").document(uid)
                .delete()
                .addOnCompleteListener(deleteTask -> deleteOwnRequests(schoolId, uid, () ->
                        db.collection("Schools").document(schoolId)
                                .collection("Teachers").document(email)
                                .get(Source.SERVER)
                                .addOnCompleteListener(teacherTask -> {
                                    if (teacherTask.isSuccessful()
                                            && teacherTask.getResult() != null
                                            && teacherTask.getResult().exists()) {
                                        done.onDone(null);
                                        return;
                                    }
                                    user.delete().addOnCompleteListener(authDelete -> {
                                        if (authDelete.isSuccessful()) {
                                            done.onDone(null);
                                            return;
                                        }
                                        Exception error = authDelete.getException();
                                        if (error instanceof FirebaseAuthRecentLoginRequiredException) {
                                            done.onDone(REQUIRES_RECENT_LOGIN);
                                            return;
                                        }
                                        done.onDone(error != null && error.getMessage() != null
                                                ? error.getMessage()
                                                : "Hesap silinemedi.");
                                    });
                                })));
    }

    private static void deleteOwnRequests(String schoolId, String uid, Runnable next) {
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("ParentRequests")
                .whereEqualTo("parentUid", uid)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null || task.getResult().isEmpty()) {
                        next.run();
                        return;
                    }
                    WriteBatch batch = FirebaseFirestore.getInstance().batch();
                    task.getResult().getDocuments().forEach(doc -> batch.delete(doc.getReference()));
                    batch.commit().addOnCompleteListener(ignored -> next.run());
                });
    }
}
