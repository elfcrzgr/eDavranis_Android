package com.elfcrzgr.e_davranis;

import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

final class SchoolPicker {
    private final TextView loading;
    private final TextView error;
    private final View retry;
    private final TextInputLayout box;
    private final AutoCompleteTextView field;
    private final List<SchoolDirectory.School> schools = new ArrayList<>();
    private final String preferredId;
    private final boolean locked;
    private String selectedId = "";
    private SelectionListener selectionListener;

    interface SelectionListener {
        void onSchoolSelected(SchoolDirectory.School school);
    }

    void setSelectionListener(SelectionListener listener) {
        selectionListener = listener;
        notifySelection();
    }

    SchoolPicker(View root, String preferredId, boolean locked) {
        this.preferredId = preferredId == null ? "" : preferredId;
        this.locked = locked;
        loading = root.findViewById(R.id.tvSchoolLoading);
        error = root.findViewById(R.id.tvSchoolError);
        retry = root.findViewById(R.id.btnSchoolRetry);
        box = root.findViewById(R.id.tilSchoolPicker);
        field = root.findViewById(R.id.actSchool);
        field.setMaxLines(1);
        field.setSingleLine(true);
        field.setEllipsize(android.text.TextUtils.TruncateAt.END);
        retry.setOnClickListener(v -> load());
        field.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < schools.size()) {
                selectedId = schools.get(position).id;
                notifySelection();
            }
        });
        load();
    }

    String selectedId() {
        return selectedId;
    }

    void selectId(String schoolId) {
        SchoolDirectory.School match = SchoolDirectory.find(schools, schoolId);
        if (match == null) {
            selectedId = schoolId == null ? "" : schoolId;
            return;
        }
        selectedId = match.id;
        field.setText(match.name, false);
        notifySelection();
    }

    private void notifySelection() {
        if (selectionListener == null) return;
        selectionListener.onSchoolSelected(SchoolDirectory.find(schools, selectedId));
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        box.setVisibility(View.GONE);
        error.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        SchoolDirectory.loadActive((loaded, message) -> {
            loading.setVisibility(View.GONE);
            if (message != null) {
                error.setText(message);
                error.setVisibility(View.VISIBLE);
                retry.setVisibility(View.VISIBLE);
                return;
            }
            schools.clear();
            schools.addAll(loaded);
            if (schools.isEmpty()) {
                error.setText("Aktif okul bulunamadı.");
                error.setVisibility(View.VISIBLE);
                retry.setVisibility(View.VISIBLE);
                return;
            }
            ArrayAdapter<SchoolDirectory.School> adapter = new ArrayAdapter<>(
                    field.getContext(), R.layout.item_school_dropdown, schools);
            field.setAdapter(adapter);
            box.setVisibility(View.VISIBLE);
            field.setEnabled(!locked);
            box.setEnabled(!locked);

            SchoolDirectory.School preferred = SchoolDirectory.isDemoSchool(preferredId, preferredId)
                    ? null
                    : SchoolDirectory.find(schools, preferredId);
            if (preferred != null) {
                selectId(preferred.id);
            } else if (schools.size() == 1) {
                selectId(schools.get(0).id);
            } else if (locked && !preferredId.isEmpty()) {
                selectedId = preferredId;
                field.setText(preferredId, false);
            }
            notifySelection();
        });
    }
}
