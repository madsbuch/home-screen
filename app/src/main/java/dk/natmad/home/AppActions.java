package dk.natmad.home;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Package-level actions shared by home and the app drawer. */
final class AppActions {
    private static final int MUTED = 0xff999999;

    private AppActions() {}

    static Dialog show(Context context, String packageName, String label) {
        ApplicationInfo info;
        try {
            info = context.getPackageManager().getApplicationInfo(packageName, 0);
        } catch (PackageManager.NameNotFoundException exception) {
            Toast.makeText(context, "This app is unavailable.", Toast.LENGTH_LONG).show();
            return null;
        }
        // Built-in apps cannot be removed normally. Settings exposes any supported
        // disable/uninstall-updates options, including device-specific restrictions.
        boolean builtIn = (info.flags & (ApplicationInfo.FLAG_SYSTEM
            | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
        Dialog dialog = new Dialog(context, R.style.AppActionsDialog);
        dialog.setTitle(label);
        dialog.setCanceledOnTouchOutside(true);

        // A floating window stays inside system bars. Scrolling keeps every action
        // reachable with a large font, a long app name, or a short landscape window.
        ScrollView sheet = new ScrollView(context);
        sheet.setId(R.id.app_actions_sheet);
        sheet.setFillViewport(false);
        sheet.setBackground(shape(context, 0xff111111, 28, 0xff303030));
        sheet.setClipToOutline(true);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(context, 20), dp(context, 24), dp(context, 20), dp(context, 20));
        sheet.addView(content, new ScrollView.LayoutParams(-1, -2));

        TextView caption = new TextView(context);
        caption.setText("APP OPTIONS");
        caption.setTextSize(11);
        caption.setLetterSpacing(0.16f);
        caption.setTextColor(MUTED);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(caption);

        TextView title = new TextView(context);
        title.setId(R.id.app_actions_title);
        title.setText(label);
        title.setTextSize(26);
        title.setTextColor(ControlStyle.WHITE);
        title.setPadding(0, dp(context, 12), 0, dp(context, 24));
        title.setCompoundDrawablesRelative(new AppIdenticon(packageName, MUTED, dp(context, 32)), null, null, null);
        title.setCompoundDrawablePadding(dp(context, 16));
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        content.addView(title, new LinearLayout.LayoutParams(-1, -2));

        content.addView(action(context, dialog, packageName, R.id.app_actions_info,
            "App info", "Permissions, storage & defaults", R.drawable.ic_app_info, false));
        if (!builtIn) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(context, 8);
            content.addView(action(context, dialog, packageName, R.id.app_actions_uninstall,
                "Uninstall", "Remove from this device", R.drawable.ic_app_uninstall, true), params);
        }

        Button cancel = new Button(context);
        cancel.setId(R.id.app_actions_cancel);
        cancel.setText("Cancel");
        cancel.setTextSize(16);
        ControlStyle.pill(cancel, false);
        cancel.setOnClickListener(ignored -> dialog.dismiss());
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(-1, -2);
        cancelParams.topMargin = dp(context, 20);
        content.addView(cancel, cancelParams);

        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.6f);
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        int width = Math.min(dp(context, 440), context.getResources().getDisplayMetrics().widthPixels - dp(context, 32));
        window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        WindowManager.LayoutParams params = window.getAttributes();
        params.y = dp(context, 16);
        window.setAttributes(params);
        return dialog;
    }

    private static Button action(Context context, Dialog dialog, String packageName, int id,
            String label, String detail, int icon, boolean uninstall) {
        Button button = new Button(context);
        button.setId(id);
        SpannableString text = new SpannableString(label + "\n" + detail);
        text.setSpan(new RelativeSizeSpan(0.75f), label.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(MUTED), label.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(text);
        button.setTextSize(18);
        button.setTextColor(ControlStyle.WHITE);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinHeight(dp(context, 80));
        button.setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16));
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        button.setCompoundDrawablePadding(dp(context, 16));
        button.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_focused}, shape(context, 0xff222222, 18, ControlStyle.WHITE));
        states.addState(new int[] {}, shape(context, 0xff1c1c1c, 18, Color.TRANSPARENT));
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), states,
            shape(context, Color.WHITE, 18, Color.TRANSPARENT)));
        button.setElevation(0);
        button.setStateListAnimator(null);
        button.setOnClickListener(ignored -> {
            dialog.dismiss();
            open(context, packageName, uninstall);
        });
        return button;
    }

    private static GradientDrawable shape(Context context, int color, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radius));
        shape.setStroke(dp(context, 1), stroke);
        return shape;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    @SuppressWarnings("deprecation")
    private static void open(Context context, String packageName, boolean uninstall) {
        // Keep the system confirmation UI on every supported Android version.
        // Nothing is removed locally; MainActivity reloads packages on resume.
        Intent intent = new Intent(uninstall ? Intent.ACTION_UNINSTALL_PACKAGE
            : Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null));
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException exception) {
            Toast.makeText(context, uninstall ? "Unable to uninstall this app. Try App info."
                : "App info is unavailable.", Toast.LENGTH_LONG).show();
        }
    }
}
