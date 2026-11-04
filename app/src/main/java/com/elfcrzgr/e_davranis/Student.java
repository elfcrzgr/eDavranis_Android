package com.elfcrzgr.e_davranis;

import java.util.Map;

public class Student {
    private String id;
    private String name;
    private String studentNo;
    private String studentClass;
    private String bolum; // <-- YENİ EKLENDİ
    private String gender;
    private String photoUrl;

    private int positiveCount;
    private int negativeCount;
    private Map<String, Integer> negativeReasons;

    public Student() {}

    public Student(String id, String name, String studentNo, String studentClass, String bolum, String gender, String photoUrl) {
        this.id = id;
        this.name = name;
        this.studentNo = studentNo;
        this.studentClass = studentClass;
        this.bolum = bolum;
        this.gender = gender;
        this.photoUrl = photoUrl;
        this.positiveCount = 0;
        this.negativeCount = 0;
    }

    // --- GETTER METODLARI ---
    public String getId() { return id; }
    public String getName() { return name; }
    public String getStudentNo() { return studentNo; }
    public String getStudentClass() { return studentClass; }
    public String getBolum() { return bolum; } // <-- YENİ
    public String getGender() { return gender; }
    public String getPhotoUrl() { return photoUrl; }

    public int getPositiveCount() { return positiveCount; }
    public int getNegativeCount() { return negativeCount; }
    public Map<String, Integer> getNegativeReasons() { return negativeReasons; }

    // --- SETTER METODLARI ---
    public void setId(String id) { this.id = id; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public void setName(String name) { this.name = name; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public void setStudentClass(String studentClass) { this.studentClass = studentClass; }
    public void setBolum(String bolum) { this.bolum = bolum; } // <-- YENİ
    public void setGender(String gender) { this.gender = gender; }

    public void setPositiveCount(int positiveCount) { this.positiveCount = positiveCount; }
    public void setNegativeCount(int negativeCount) { this.negativeCount = negativeCount; }
    public void setNegativeReasons(Map<String, Integer> negativeReasons) { this.negativeReasons = negativeReasons; }
}