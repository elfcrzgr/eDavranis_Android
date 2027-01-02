package com.elfcrzgr.e_davranis;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ParentRequests {
    static final String MAX_PARENTS =
            "Bu öğrenciye en fazla 2 veli bağlanabilir. Yeni veli eklemek için önce mevcut bir veliyi kaldırın.";

    interface Done {
        void onDone(String error);
    }

    interface ListDone {
        void onDone(List<DocumentSnapshot> docs, String error);
    }

    private ParentRequests() {}

    static String cleanStudentNo(String studentNo) {
        return studentNo == null ? "" : studentNo.trim();
    }

    static void submit(String schoolId, String parentName, String parentPhone,
                       String studentName, String studentClass, String studentNo, Done done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String no = cleanStudentNo(studentNo);
        if (user == null || schoolId == null || schoolId.isEmpty() || no.isEmpty()) {
            done.onDone("Başvuru gönderilemedi.");
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("parentUid", user.getUid());
        data.put("parentEmail", user.getEmail() != null ? user.getEmail() : "");
        data.put("parentName", parentName);
        data.put("parentPhone", parentPhone);
        data.put("studentNo", no);
        data.put("studentName", studentName);
        data.put("studentClass", studentClass);
        data.put("status", "pending");
        data.put("kvkkVersion", KvkkText.VERSION);
        data.put("kvkkReadAt", FieldValue.serverTimestamp());
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("reviewedAt", null);
        data.put("reviewedBy", null);
        data.put("rejectReason", null);

        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("ParentRequests").document(user.getUid() + "_" + no)
                .set(data)
                .addOnCompleteListener(task -> done.onDone(task.isSuccessful() ? null : message(task.getException())));
    }

    static void loadMine(String schoolId, ListDone done) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            done.onDone(new ArrayList<>(), "Oturum bulunamadı.");
            return;
        }
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("ParentRequests")
                .whereEqualTo("parentUid", user.getUid())
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        done.onDone(new ArrayList<>(), message(task.getException()));
                        return;
                    }
                    done.onDone(task.getResult().getDocuments(), null);
                });
    }

    static void loadPending(String schoolId, ListDone done) {
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("ParentRequests")
                .whereEqualTo("status", "pending")
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        done.onDone(new ArrayList<>(), message(task.getException()));
                        return;
                    }
                    done.onDone(task.getResult().getDocuments(), null);
                });
    }

    static void approve(String schoolId, DocumentSnapshot request, Done done) {
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null || admin.getEmail() == null || request == null) {
            done.onDone("Onaylanamadı.");
            return;
        }
        String parentUid = request.getString("parentUid");
        String requestNo = cleanStudentNo(fieldText(request, "studentNo"));
        if (parentUid == null || requestNo.isEmpty()) {
            done.onDone("Başvuru eksik.");
            return;
        }
        loadStudents(schoolId, (students, studentError) -> {
            if (studentError != null) {
                done.onDone(studentError);
                return;
            }
            String studentNo = canonicalStudentNo(requestNo, students);
            approveWithStudentNo(schoolId, request, parentUid, studentNo, requestNo, done);
        });
    }

    private static void approveWithStudentNo(String schoolId, DocumentSnapshot request, String parentUid,
                                             String studentNo, String requestNo, Done done) {
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null || admin.getEmail() == null) {
            done.onDone("Onaylanamadı.");
            return;
        }
        findLinkedParentsForForms(schoolId, studentNo, requestNo, (docs, error) -> {
            if (error != null) {
                done.onDone(error);
                return;
            }
            int others = 0;
            for (DocumentSnapshot doc : docs) {
                if (!parentUid.equals(doc.getId())) others++;
            }
            if (others >= 2) {
                done.onDone(MAX_PARENTS);
                return;
            }
            String adminEmail = admin.getEmail();
            WriteBatch batch = FirebaseFirestore.getInstance().batch();
            batch.update(request.getReference(),
                    "status", "approved",
                    "reviewedBy", adminEmail,
                    "reviewedAt", FieldValue.serverTimestamp(),
                    "rejectReason", null);

            Map<String, Object> parent = new HashMap<>();
            parent.put("email", request.getString("parentEmail"));
            parent.put("studentNos", FieldValue.arrayUnion(studentNo));
            parent.put("parentName", request.getString("parentName"));
            parent.put("parentPhone", request.getString("parentPhone"));
            parent.put("kvkkVersion", request.getString("kvkkVersion"));
            parent.put("kvkkReadAt", request.get("kvkkReadAt"));
            parent.put("approvedBy", adminEmail);
            parent.put("approvedAt", FieldValue.serverTimestamp());
            Map<String, Object> link = new HashMap<>();
            link.put("approvedBy", adminEmail);
            link.put("approvedAt", FieldValue.serverTimestamp());
            link.put("requestId", request.getId());
            parent.put("studentLinks", java.util.Collections.singletonMap(studentNo, link));
            batch.set(FirebaseFirestore.getInstance()
                    .collection("Schools").document(schoolId)
                    .collection("Parents").document(parentUid), parent, SetOptions.merge());
            batch.commit().addOnCompleteListener(task ->
                    done.onDone(task.isSuccessful() ? null : message(task.getException())));
        });
    }

    static void reject(String schoolId, DocumentSnapshot request, String reason, Done done) {
        FirebaseUser admin = FirebaseAuth.getInstance().getCurrentUser();
        if (admin == null || admin.getEmail() == null || request == null) {
            done.onDone("Reddedilemedi.");
            return;
        }
        request.getReference().update(
                "status", "rejected",
                "reviewedBy", admin.getEmail(),
                "reviewedAt", FieldValue.serverTimestamp(),
                "rejectReason", reason == null || reason.trim().isEmpty() ? null : reason.trim()
        ).addOnCompleteListener(task -> done.onDone(task.isSuccessful() ? null : message(task.getException())));
    }

    static void loadLinkedParents(String schoolId, String studentNo, ListDone done) {
        findLinkedParents(schoolId, cleanStudentNo(studentNo), done);
    }

    static void unlink(String schoolId, String parentUid, String studentNo, Done done) {
        String no = cleanStudentNo(studentNo);
        List<Object> values = studentNoValues(no);
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("Parents").document(parentUid)
                .update(
                        FieldPath.of("studentNos"), FieldValue.arrayRemove(values.toArray()),
                        FieldPath.of("studentLinks", no), FieldValue.delete())
                .addOnCompleteListener(task -> {
                    String unlinkError = task.isSuccessful() ? null : message(task.getException());
                    deleteMatchingRequests(schoolId, parentUid, no, deleteError ->
                            done.onDone(unlinkError != null ? unlinkError : deleteError));
                });
    }

    static boolean sameStudentKey(String left, String right) {
        String a = stripAtp(cleanStudentNo(left));
        String b = stripAtp(cleanStudentNo(right));
        return !a.isEmpty() && a.equalsIgnoreCase(b);
    }

    static boolean requestMatchesStudent(DocumentSnapshot request, String studentNo) {
        if (request == null) return false;
        if (sameStudentKey(fieldText(request, "studentNo"), studentNo)) return true;
        return sameStudentKey(fieldText(request, "requestedStudentNo"), studentNo);
    }

    private static void deleteMatchingRequests(String schoolId, String parentUid, String studentNo, Done done) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("Schools").document(schoolId)
                .collection("ParentRequests")
                .whereEqualTo("parentUid", parentUid)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        done.onDone(message(task.getException()));
                        return;
                    }
                    WriteBatch batch = db.batch();
                    int deletes = 0;
                    for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                        boolean idMatch = doc.getId().equals(parentUid + "_" + studentNo)
                                || doc.getId().equals(parentUid + "_" + stripAtp(studentNo))
                                || doc.getId().equals(parentUid + "_ATP_" + stripAtp(studentNo));
                        if (idMatch || requestMatchesStudent(doc, studentNo)) {
                            batch.delete(doc.getReference());
                            deletes++;
                        }
                    }
                    if (deletes == 0) {
                        done.onDone(null);
                        return;
                    }
                    batch.commit().addOnCompleteListener(commit ->
                            done.onDone(commit.isSuccessful() ? null : message(commit.getException())));
                });
    }

    interface MatchDone {
        void onDone(StudentMatch match, String error);
    }

    static final class StudentMatch {
        static final int MATCHED = 1;
        static final int MISMATCH = 2;
        static final int MISSING = 3;

        final int kind;
        final String realName;
        final String realClass;
        final String canonicalNo;

        StudentMatch(int kind, String realName, String realClass, String canonicalNo) {
            this.kind = kind;
            this.realName = realName == null ? "" : realName;
            this.realClass = realClass == null ? "" : realClass;
            this.canonicalNo = canonicalNo == null ? "" : canonicalNo;
        }
    }

    static void loadStudents(String schoolId, ListDone done) {
        FirebaseFirestore.getInstance()
                .collection("Schools").document(schoolId)
                .collection("Students")
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        done.onDone(new ArrayList<>(), message(task.getException()));
                        return;
                    }
                    done.onDone(task.getResult().getDocuments(), null);
                });
    }

    static StudentMatch matchStudent(DocumentSnapshot request, List<DocumentSnapshot> students) {
        String studentNo = fieldText(request, "studentNo");
        DocumentSnapshot found = null;
        for (DocumentSnapshot student : students) {
            if (sameStudentNo(studentNo, student)) {
                found = student;
                break;
            }
        }
        if (found == null) return new StudentMatch(StudentMatch.MISSING, "", "", "");
        String realName = fieldText(found, "name");
        String realClass = fieldText(found, "studentClass");
        boolean nameOk = normalizeName(fieldText(request, "studentName")).equals(normalizeName(realName));
        boolean classOk = normalizeClass(fieldText(request, "studentClass")).equals(normalizeClass(realClass));
        return new StudentMatch(
                nameOk && classOk ? StudentMatch.MATCHED : StudentMatch.MISMATCH,
                realName,
                realClass,
                storedStudentNo(found));
    }

    static String canonicalStudentNo(String requestNo, List<DocumentSnapshot> students) {
        for (DocumentSnapshot student : students) {
            if (sameStudentNo(requestNo, student)) return storedStudentNo(student);
        }
        return cleanStudentNo(requestNo);
    }

    private static String storedStudentNo(DocumentSnapshot student) {
        String stored = fieldText(student, "studentNo");
        return stored.isEmpty() ? student.getId() : stored;
    }

    static String fieldText(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static boolean sameStudentNo(String requestNo, DocumentSnapshot student) {
        String want = stripAtp(requestNo);
        if (want.isEmpty()) return false;
        if (stripAtp(student.getId()).equalsIgnoreCase(want)) return true;
        return stripAtp(fieldText(student, "studentNo")).equalsIgnoreCase(want);
    }

    private static String stripAtp(String value) {
        String clean = value == null ? "" : value.trim();
        if (clean.regionMatches(true, 0, "ATP_", 0, 4)) return clean.substring(4).trim();
        return clean;
    }

    private static String normalizeName(String value) {
        return value == null ? "" : value.trim().toLowerCase(new Locale("tr", "TR")).replaceAll("\\s+", " ");
    }

    private static String normalizeClass(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase(new Locale("tr", "TR")).replace(" ", "").replace("-", "");
    }

    private static List<Object> studentNoValues(String no) {
        List<Object> values = new ArrayList<>();
        values.add(no);
        if (no.matches("\\d+")) {
            try {
                long number = Long.parseLong(no);
                values.add(number);
                if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) values.add((int) number);
            } catch (NumberFormatException ignored) {
            }
        }
        return values;
    }

    static String statusLabel(String status) {
        if ("approved".equals(status)) return "Onaylandı";
        if ("rejected".equals(status)) return "Reddedildi";
        return "Onay bekliyor";
    }

    static String dateLabel(DocumentSnapshot doc) {
        Timestamp created = doc.getTimestamp("createdAt");
        if (created == null) return "";
        return android.text.format.DateFormat.format("dd.MM.yyyy HH:mm", created.toDate()).toString();
    }

    private static void findLinkedParentsForForms(String schoolId, String canonicalNo, String requestNo, ListDone done) {
        List<String> forms = new ArrayList<>();
        addForm(forms, canonicalNo);
        addForm(forms, stripAtp(canonicalNo));
        addForm(forms, requestNo);
        addForm(forms, stripAtp(requestNo));
        findLinkedParents(schoolId, forms, done);
    }

    private static void addForm(List<String> forms, String value) {
        String clean = cleanStudentNo(value);
        if (!clean.isEmpty() && !forms.contains(clean)) forms.add(clean);
    }

    private static void findLinkedParents(String schoolId, String studentNo, ListDone done) {
        List<String> forms = new ArrayList<>();
        addForm(forms, studentNo);
        addForm(forms, stripAtp(studentNo));
        findLinkedParents(schoolId, forms, done);
    }

    private static void findLinkedParents(String schoolId, List<String> forms, ListDone done) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<Object> lookups = new ArrayList<>();
        for (String studentNo : forms) {
            lookups.add(studentNo);
            if (studentNo.matches("\\d+")) {
                try {
                    lookups.add(Long.parseLong(studentNo));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (lookups.isEmpty()) {
            done.onDone(new ArrayList<>(), null);
            return;
        }
        Map<String, DocumentSnapshot> found = new HashMap<>();
        final int[] left = {lookups.size()};
        final String[] error = {null};
        for (Object lookup : lookups) {
            db.collection("Schools").document(schoolId)
                    .collection("Parents")
                    .whereArrayContains("studentNos", lookup)
                    .get()
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful() || task.getResult() == null) {
                            error[0] = message(task.getException());
                        } else {
                            QuerySnapshot snap = task.getResult();
                            for (DocumentSnapshot doc : snap.getDocuments()) found.put(doc.getId(), doc);
                        }
                        left[0]--;
                        if (left[0] == 0) {
                            done.onDone(new ArrayList<>(found.values()), error[0]);
                        }
                    });
        }
    }

    private static String message(Exception error) {
        return error != null && error.getMessage() != null ? error.getMessage() : "İşlem tamamlanamadı.";
    }
}
