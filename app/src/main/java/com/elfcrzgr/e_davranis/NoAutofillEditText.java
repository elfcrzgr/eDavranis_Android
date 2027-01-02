package com.elfcrzgr.e_davranis;

import android.content.Context;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewStructure;
import android.view.autofill.AutofillValue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.google.android.material.textfield.TextInputEditText;

public class NoAutofillEditText extends TextInputEditText {

    public NoAutofillEditText(@NonNull Context context) {
        super(context);
        disableAutofill();
    }

    public NoAutofillEditText(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        disableAutofill();
    }

    public NoAutofillEditText(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        disableAutofill();
    }

    private void disableAutofill() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
    }

    @Override
    @RequiresApi(api = Build.VERSION_CODES.O)
    public int getAutofillType() {
        return View.AUTOFILL_TYPE_NONE;
    }

    @Override
    @RequiresApi(api = Build.VERSION_CODES.O)
    public void autofill(AutofillValue value) {
        // Ignore autofill writes from Google Autofill, Samsung Pass, and similar providers.
    }

    @Override
    @RequiresApi(api = Build.VERSION_CODES.O)
    public void onProvideAutofillStructure(ViewStructure structure, int flags) {
        // Omit this field from the autofill structure.
    }
}
