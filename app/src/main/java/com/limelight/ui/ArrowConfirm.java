package com.limelight.ui;

import android.app.AlertDialog;
import android.widget.Button;

/** One look for the answer that ends or removes something. */
public final class ArrowConfirm {
    private ArrowConfirm() {}
    /** Call after show(). The words of the button still have to name what happens. */
    public static AlertDialog danger(AlertDialog dialog) {
        Button yes = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (yes != null) yes.setTextColor(ArrowStyle.DANGER);
        return dialog;
    }
}
