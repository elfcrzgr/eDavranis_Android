package com.elfcrzgr.e_davranis;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.card.MaterialCardView;
import java.util.List;

public class StudentAdapter extends RecyclerView.Adapter<StudentAdapter.StudentViewHolder> {

    private List<Student> studentList;
    private OnStudentClickListener listener;

    public interface OnStudentClickListener {
        void onStudentClick(Student student);
    }

    public StudentAdapter(List<Student> studentList, OnStudentClickListener listener) {
        this.studentList = studentList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public StudentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_student, parent, false);
        return new StudentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StudentViewHolder holder, int position) {
        Student student = studentList.get(position);

        String name = student.getName() != null ? student.getName() : "İsimsiz";
        holder.tvStudentName.setText(name);

        String cls = student.getStudentClass() != null ? student.getStudentClass() : "-";
        String no = student.getStudentNo() != null ? student.getStudentNo() : "-";
        String bolum = student.getBolum();

        // Bölüm varsa ismin altındaki detaya eklenir
        if (bolum != null && !bolum.trim().isEmpty()) {
            holder.tvStudentDetails.setText(bolum + "\n" + cls + "  •  No: " + no);
        } else {
            holder.tvStudentDetails.setText(cls + "  •  No: " + no);
        }

        holder.tvPosBadge.setText("+" + student.getPositiveCount());
        holder.tvNegBadge.setText("-" + student.getNegativeCount());

        String gender = student.getGender() != null ? student.getGender() : "E";

        if (gender.equalsIgnoreCase("K")) {
            holder.cardStudent.setCardBackgroundColor(Color.parseColor("#FCE4EC"));
            holder.tvStudentName.setTextColor(Color.parseColor("#C2185B"));
        } else {
            holder.cardStudent.setCardBackgroundColor(Color.parseColor("#E3F2FD"));
            holder.tvStudentName.setTextColor(Color.parseColor("#1565C0"));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onStudentClick(student);
            }
        });
    }

    @Override
    public int getItemCount() {
        return studentList.size();
    }

    public static class StudentViewHolder extends RecyclerView.ViewHolder {
        TextView tvStudentName, tvStudentDetails, tvPosBadge, tvNegBadge;
        MaterialCardView cardStudent;

        public StudentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStudentName = itemView.findViewById(R.id.tvStudentName);
            tvStudentDetails = itemView.findViewById(R.id.tvStudentDetails);
            tvPosBadge = itemView.findViewById(R.id.tvPosBadge);
            tvNegBadge = itemView.findViewById(R.id.tvNegBadge);
            cardStudent = itemView.findViewById(R.id.cardStudent);
        }
    }
}