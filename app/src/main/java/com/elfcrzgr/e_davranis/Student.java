package com.elfcrzgr.e_davranis;

import java.util.Map;

public class Student {
    private String id;
    private String name;
    private String studentNo;
    private String studentClass;
    private String gender;
    private String photoUrl; // Fotoğraf linki

    // --- YENİ EKLENEN DEĞİŞKENLER ---
    private int positiveCount;
    private int negativeCount;
    private Map<String, Integer> negativeReasons;

    // Firebase için boş yapıcı metod (Zorunlu)
    public Student() {}

    public Student(String id, String name, String studentNo, String studentClass, String gender, String photoUrl) {
        this.id = id;
        this.name = name;
        this.studentNo = studentNo;
        this.studentClass = studentClass;
        this.gender = gender;
        this.photoUrl = photoUrl;
        // Varsayılan olarak 0 atayalım
        this.positiveCount = 0;
        this.negativeCount = 0;
    }

    // --- ESKİ GETTER METODLARI ---
    public String getId() { return id; }
    public String getName() { return name; }
    public String getStudentNo() { return studentNo; }
    public String getStudentClass() { return studentClass; }
    public String getGender() { return gender; }
    public String getPhotoUrl() { return photoUrl; }

    // --- YENİ GETTER METODLARI (Hatayı Çözen Kısım) ---
    public int getPositiveCount() { return positiveCount; }
    public int getNegativeCount() { return negativeCount; }
    public Map<String, Integer> getNegativeReasons() { return negativeReasons; }

    // --- SETTER METODLARI ---
    public void setId(String id) { this.id = id; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public void setName(String name) { this.name = name; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public void setStudentClass(String studentClass) { this.studentClass = studentClass; }
    public void setGender(String gender) { this.gender = gender; }

    // --- YENİ SETTER METODLARI ---
    public void setPositiveCount(int positiveCount) { this.positiveCount = positiveCount; }
    public void setNegativeCount(int negativeCount) { this.negativeCount = negativeCount; }
    public void setNegativeReasons(Map<String, Integer> negativeReasons) { this.negativeReasons = negativeReasons; }
}