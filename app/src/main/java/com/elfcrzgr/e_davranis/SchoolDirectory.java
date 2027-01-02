package com.elfcrzgr.e_davranis;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SchoolDirectory {
    static final class School {
        final String id;
        final String name;

        School(String id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    interface Callback {
        void onLoaded(List<School> schools, String error);
    }

    private SchoolDirectory() {}

    static void loadActive(Callback callback) {
        FirebaseFirestore.getInstance().collection("Schools").get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        Exception error = task.getException();
                        String message = error != null && error.getMessage() != null
                                ? error.getMessage()
                                : "Okullar yüklenemedi.";
                        callback.onLoaded(new ArrayList<>(), message);
                        return;
                    }
                    List<School> schools = new ArrayList<>();
                    for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                        if (!isActive(doc.getString("status"))) continue;
                        String name = doc.getString("name");
                        if (name == null || name.trim().isEmpty()) name = doc.getId();
                        name = name.trim();
                        if (isDemoSchool(doc.getId(), name)) continue;
                        schools.add(new School(doc.getId(), name));
                    }
                    Collator collator = Collator.getInstance(new Locale("tr", "TR"));
                    schools.sort((a, b) -> collator.compare(a.name, b.name));
                    callback.onLoaded(schools, null);
                });
    }

    static School find(List<School> schools, String schoolId) {
        if (schoolId == null || schoolId.isEmpty()) return null;
        for (School school : schools) {
            if (school.id.equalsIgnoreCase(schoolId)) return school;
        }
        return null;
    }

    static boolean isDemoSchool(String id, String name) {
        String cleanId = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        String cleanName = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        return cleanId.equals("demo-okul")
                || cleanId.equals("demo")
                || cleanId.contains("demo")
                || cleanName.contains("demo");
    }

    private static boolean isActive(String status) {
        if (status == null) return true;
        String clean = status.trim().toLowerCase(Locale.ROOT);
        return !clean.equals("passive") && !clean.equals("inactive");
    }
}
