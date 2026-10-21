package com.elfcrzgr.e_davranis;

import com.google.firebase.firestore.Exclude;
import java.util.List;

public class BehaviorRecord {
    private String studentNo, studentName, category, imageUrl, teacherName, teacherEmail;
    private List<String> behaviors;
    private long timestamp;
    private String docId;

    public BehaviorRecord() {}

    public BehaviorRecord(String studentNo, String studentName, String category, List<String> behaviors, String imageUrl, long timestamp, String teacherName, String teacherEmail) {
        this.studentNo = studentNo;
        this.studentName = studentName;
        this.category = category;
        this.behaviors = behaviors;
        this.imageUrl = imageUrl;
        this.timestamp = timestamp;
        this.teacherName = teacherName;
        this.teacherEmail = teacherEmail;
    }

    @Exclude
    public String getDocId() { return docId; }
    public void setDocId(String docId) { this.docId = docId; }

    public String getStudentNo() { return studentNo; }
    public String getStudentName() { return studentName; }
    public String getCategory() { return category; }
    public List<String> getBehaviors() { return behaviors; }
    public String getImageUrl() { return imageUrl; }
    public long getTimestamp() { return timestamp; }
    public String getTeacherName() { return teacherName; }
    public String getTeacherEmail() { return teacherEmail; }
}