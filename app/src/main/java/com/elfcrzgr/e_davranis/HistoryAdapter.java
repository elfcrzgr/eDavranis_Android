package com.elfcrzgr.e_davranis;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.card.MaterialCardView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private List<BehaviorRecord> list;
    private String currentEmail;
    private OnActionCallback callback;
    private boolean readOnly;

    public interface OnActionCallback {
        void onDelete(BehaviorRecord record);
        void onUpdate(BehaviorRecord record);
    }

    public HistoryAdapter(List<BehaviorRecord> list, String email, OnActionCallback callback) {
        this(list, email, callback, false);
    }

    public HistoryAdapter(List<BehaviorRecord> list, String email, OnActionCallback callback, boolean readOnly) {
        this.list = list;
        this.currentEmail = email;
        this.callback = callback;
        this.readOnly = readOnly;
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
        holder.cat.setText(r.getCategory() != null ? r.getCategory() : "");
        holder.behaviors.setText(r.getBehaviors() != null ? String.join(", ", r.getBehaviors()) : "");

        String name = (r.getTeacherName() != null && !r.getTeacherName().isEmpty()) ? r.getTeacherName() : r.getTeacherEmail();
        holder.teacher.setText("Öğretmen: " + (name != null ? name : ""));

        boolean positive = "Olumlu".equals(r.getCategory());
        boolean isDarkMode = !readOnly && (holder.itemView.getContext().getResources().getConfiguration().uiMode &
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;

        int colorPositive = isDarkMode ? 0xFF81C784 : 0xFF43A047;
        int colorNegative = isDarkMode ? 0xFFE57373 : 0xFFE53935;
        int colorTeacher  = isDarkMode ? 0xFF64B5F6 : 0xFF1A73E8;

        holder.cat.setTextColor(positive ? colorPositive : colorNegative);
        holder.teacher.setTextColor(colorTeacher);

        if (readOnly) {
            holder.date.setTextColor(0xFF888888);
            holder.behaviors.setTextColor(0xFF000000);
            if (holder.itemView instanceof MaterialCardView) {
                ((MaterialCardView) holder.itemView).setCardBackgroundColor(
                        Color.parseColor(positive ? "#E8F5E9" : "#FFEBEE"));
            }
        }

        boolean canEdit = !readOnly
                && callback != null
                && r.getTeacherEmail() != null
                && currentEmail != null
                && r.getTeacherEmail().equalsIgnoreCase(currentEmail);
        holder.actionGroup.setVisibility(canEdit ? View.VISIBLE : View.GONE);

        holder.btnDelete.setOnClickListener(v -> {
            if (callback != null) callback.onDelete(r);
        });
        holder.btnUpdate.setOnClickListener(v -> {
            if (callback != null) callback.onUpdate(r);
        });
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
