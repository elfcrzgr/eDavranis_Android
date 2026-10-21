package com.elfcrzgr.e_davranis;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private List<BehaviorRecord> list;
    private String currentEmail;
    private OnActionCallback callback;

    public interface OnActionCallback {
        void onDelete(BehaviorRecord record);
        void onUpdate(BehaviorRecord record);
    }

    public HistoryAdapter(List<BehaviorRecord> list, String email, OnActionCallback callback) {
        this.list = list;
        this.currentEmail = email;
        this.callback = callback;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BehaviorRecord r = list.get(position);
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMMM yyyy, HH:mm", new Locale("tr"));

        holder.date.setText(sdf.format(new Date(r.getTimestamp())));
        holder.cat.setText(r.getCategory());
        holder.behaviors.setText(String.join(", ", r.getBehaviors()));

        // ÖĞRETMEN ADI DÜZELTME
        String name = (r.getTeacherName() != null && !r.getTeacherName().isEmpty()) ? r.getTeacherName() : r.getTeacherEmail();
        holder.teacher.setText("Öğretmen: " + name);

        // --- GECE/GÜNDÜZ MODU KONTROLÜ VE DİNAMİK RENKLER ---
        boolean isDarkMode = (holder.itemView.getContext().getResources().getConfiguration().uiMode &
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;

        // Gece modunda parlayan açık (neon) tonlar, gündüz modunda standart koyu tonlar
        int colorPositive = isDarkMode ? 0xFF81C784 : 0xFF43A047; // Açık Yeşil / Standart Yeşil
        int colorNegative = isDarkMode ? 0xFFE57373 : 0xFFE53935; // Açık Kırmızı / Standart Kırmızı
        int colorTeacher  = isDarkMode ? 0xFF64B5F6 : 0xFF1A73E8; // Açık Mavi  / Standart Mavi

        // Dinamik renkleri uygula
        holder.cat.setTextColor("Olumlu".equals(r.getCategory()) ? colorPositive : colorNegative);
        holder.teacher.setTextColor(colorTeacher);

        if (r.getTeacherEmail() != null && r.getTeacherEmail().equalsIgnoreCase(currentEmail)) {
            holder.actionGroup.setVisibility(View.VISIBLE);
        } else {
            holder.actionGroup.setVisibility(View.GONE);
        }

        holder.btnDelete.setOnClickListener(v -> callback.onDelete(r));
        holder.btnUpdate.setOnClickListener(v -> callback.onUpdate(r));
    }
    @Override
    public int getItemCount() { return list.size(); }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView date, cat, behaviors, teacher;
        LinearLayout actionGroup;
        ImageButton btnDelete, btnUpdate;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            date = itemView.findViewById(R.id.tvHistoryDate);
            cat = itemView.findViewById(R.id.tvHistoryCategory);
            behaviors = itemView.findViewById(R.id.tvHistoryBehaviors);
            teacher = itemView.findViewById(R.id.tvHistoryTeacher);
            actionGroup = itemView.findViewById(R.id.llHistoryActions);
            btnDelete = itemView.findViewById(R.id.btnDeleteRecord);
            btnUpdate = itemView.findViewById(R.id.btnEditRecord);
        }
    }
}