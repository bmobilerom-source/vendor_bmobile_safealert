/*
 * Copyright (C) 2026 BMobile
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.bmobile.safealert.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;

/**
 * Keeps SafeAlert / KidSafety on the fixed System AI blue tokens.
 * Monet DynamicColors made toggles/surfaces purple and hurt contrast.
 */
public final class SafeAlertTheme {

    private SafeAlertTheme() {}

    public static void applyActivityTheme(Activity activity) {
        // Fixed Theme.SafeAlert — do not apply Monet.
    }

    /** android.app.AlertDialog ignores some theme text attrs — force readable title/body colors. */
    public static void applyDialogTextColors(AlertDialog dialog, Context context) {
        int textColor = ContextCompat.getColor(context, R.color.safealert_category_title);
        TextView titleView = dialog.findViewById(android.R.id.title);
        if (titleView != null) {
            titleView.setTextColor(textColor);
        }
        TextView messageView = dialog.findViewById(android.R.id.message);
        if (messageView != null) {
            messageView.setTextColor(textColor);
        }
    }
}
