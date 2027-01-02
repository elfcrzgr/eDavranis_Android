package com.elfcrzgr.e_davranis;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class SchoolDirectory {
    private static final Pattern LONG_SCHOOL_TYPE = Pattern.compile(
            "(?iu)\\s*Mesleki ve Teknik Anadolu Lisesi\\s*");

    static final class School {
        final String id;
        final String name;
        final List<String> classes;

        School(String id, String name, List<String> classes) {
            this.id = id;
            this.name = name;
            this.classes = classes;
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
        FirebaseFirestore.getInstance().collection("PublicSchools").get()
                .addOnCompleteListener(publicTask -> {
                    if (publicTask.isSuccessful()
                            && publicTask.getResult() != null
                            && !publicTask.getResult().isEmpty()) {
                        callback.onLoaded(parse(publicTask.getResult()), null);
                        return;
                    }
                    FirebaseFirestore.getInstance().collection("Schools").get()
                            .addOnCompleteListener(schoolTask -> {
                                if (!schoolTask.isSuccessful() || schoolTask.getResult() == null) {
                                    callback.onLoaded(new ArrayList<>(), "Okullar yüklenemedi.");
                                    return;
                                }
                                callback.onLoaded(parse(schoolTask.getResult()), null);
                            });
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

    private static List<School> parse(QuerySnapshot snapshot) {
        List<School> schools = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            if (!isActive(doc.getString("status"))) continue;
            String name = doc.getString("name");
            String shortName = doc.getString("shortName");
            if (isDemoSchool(doc.getId(), name) || isDemoSchool(doc.getId(), shortName)) continue;
            schools.add(new School(doc.getId(), displayName(shortName, name, doc.getId()), readClasses(doc)));
        }
        Collator collator = Collator.getInstance(new Locale("tr", "TR"));
        schools.sort((a, b) -> collator.compare(a.name, b.name));
        return schools;
    }

    static String displayName(String shortName, String name, String id) {
        if (shortName != null && !shortName.trim().isEmpty()) return shortName.trim();
        String base = name == null || name.trim().isEmpty() ? id : name.trim();
        String shortened = LONG_SCHOOL_TYPE.matcher(base).replaceAll(" MTAL").trim().replaceAll("\\s+", " ");
        return shortened.isEmpty() ? base : shortened;
    }

    static List<String> readClasses(DocumentSnapshot doc) {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        Object raw = doc.get("classes");
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item == null) continue;
                String value = String.valueOf(item).trim();
                if (!value.isEmpty()) unique.add(value);
            }
        }
        List<String> classes = new ArrayList<>(unique);
        Collator collator = Collator.getInstance(new Locale("tr", "TR"));
        classes.sort(collator::compare);
        return classes;
    }

    private static boolean isActive(String status) {
        if (status == null) return true;
        String clean = status.trim().toLowerCase(Locale.ROOT);
        return !clean.equals("passive") && !clean.equals("inactive");
    }
}
