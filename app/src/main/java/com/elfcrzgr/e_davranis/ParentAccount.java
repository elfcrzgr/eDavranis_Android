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

        long lastSignIn = user.getMetadata() != null ? user.getMetadata().getLastSignInTimestamp() : 0L;
        if (lastSignIn <= 0L || System.currentTimeMillis() - lastSignIn > 240_000L) {
            done.onDone(REQUIRES_RECENT_LOGIN);
            return;
        }

        String email = user.getEmail();
        String uid = user.getUid();
        ParentPush.beginAccountDeletion();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.DocumentReference parentRef = db.collection("Schools").document(schoolId)
                .collection("Parents").document(uid);
        parentRef.get(Source.SERVER).addOnCompleteListener(readTask -> {
            if (!readTask.isSuccessful() || readTask.getResult() == null) {
                ParentPush.endAccountDeletion();
                Exception error = readTask.getException();
                done.onDone(error != null && error.getMessage() != null ? error.getMessage() : "Hesap silinemedi.");
                return;
            }
            com.google.firebase.firestore.DocumentSnapshot parentDoc = readTask.getResult();
            java.util.List<String> studentNos = normalizedStudentNos(parentDoc.get("studentNos"));
            boolean alreadyDeleted = Boolean.TRUE.equals(parentDoc.getBoolean("deletedByParent"));
            Runnable afterParentWrite = () -> deleteOwnRequests(schoolId, uid, () ->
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
                                    ParentPush.endAccountDeletion();
                                    done.onDone(error != null && error.getMessage() != null
                                            ? error.getMessage()
                                            : "Hesap silinemedi.");
                                });
                            }));

            if (alreadyDeleted || !parentDoc.exists()) {
                afterParentWrite.run();
            } else if (!studentNos.isEmpty()) {
                Map<String, Object> tombstone = new HashMap<>();
                tombstone.put("deletedByParent", true);
                tombstone.put("deletedAt", FieldValue.serverTimestamp());
                tombstone.put("deletedStudentNos", studentNos);
                tombstone.put("studentNos", new java.util.ArrayList<String>());
                parentRef.set(tombstone).addOnCompleteListener(writeTask -> {
                    if (!writeTask.isSuccessful()) {
                        ParentPush.endAccountDeletion();
                        Exception error = writeTask.getException();
                        done.onDone(error != null && error.getMessage() != null
                                ? error.getMessage()
                                : "Hesap silinemedi.");
                        return;
                    }
                    afterParentWrite.run();
                });
            } else {
                parentRef.delete().addOnCompleteListener(writeTask -> {
                    if (!writeTask.isSuccessful()) {
                        ParentPush.endAccountDeletion();
                        Exception error = writeTask.getException();
                        done.onDone(error != null && error.getMessage() != null
                                ? error.getMessage()
                                : "Hesap silinemedi.");
                        return;
                    }
                    afterParentWrite.run();
                });
            }
        });
    }

    private static java.util.List<String> normalizedStudentNos(Object raw) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (!(raw instanceof java.util.List)) return out;
        for (Object item : (java.util.List<?>) raw) {
            if (item == null) continue;
            String text = String.valueOf(item).trim();
            if (text.isEmpty() || "null".equals(text)) continue;
            if (item instanceof Number) {
                text = String.valueOf(((Number) item).longValue());
            }
            if (!out.contains(text)) out.add(text);
        }
        return out;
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
