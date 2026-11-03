package dk.natmad.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

/** Capture outgoing intents so checks never uninstall an existing app. */
final class AppActionsSmokeChecks {
    static void run(Instrumentation test, Activity activity) {
        test.runOnMainSync(() -> {
            require(activity.checkSelfPermission("android.permission.REQUEST_DELETE_PACKAGES")
                == PackageManager.PERMISSION_GRANTED, "Uninstall request permission is missing");
            activity.onBackPressed();
            ViewGroup root = activity.findViewById(android.R.id.content);
            checkRows(root);
            findDrawer(root).performClick();
            checkRows(root);

            Fixture context = new Fixture(activity);
            String target = activity.getPackageName();
            AlertDialog dialog = AppActions.show(context, target, "Test app");
            require(dialog.getListView().getAdapter().getCount() == 2, "User apps need both actions");
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            require(context.opened == null, "Cancel must not launch anything");

            dialog = AppActions.show(context, target, "Test app");
            choose(dialog, 0);
            require(Intent.ACTION_UNINSTALL_PACKAGE.equals(context.opened.getAction()),
                "Uninstall must open Android confirmation");
            require(("package:" + target).equals(context.opened.getDataString()),
                "Uninstall must target the selected package");
            require(context.opened.getComponent() == null, "Do not hardcode a vendor uninstaller");
            dialog = AppActions.show(context, target, "Test app");
            choose(dialog, 1);
            require(Settings.ACTION_APPLICATION_DETAILS_SETTINGS.equals(context.opened.getAction())
                && ("package:" + target).equals(context.opened.getDataString()), "App info targets wrong app");

            dialog = AppActions.show(context, "android", "Android");
            require(dialog.getListView().getAdapter().getCount() == 1
                && "App info".equals(dialog.getListView().getAdapter().getItem(0)),
                "Built-in apps must offer Settings instead of removal");
            dialog.dismiss();
            require(AppActions.show(context, "dk.natmad.missing.test.app", "Missing") == null,
                "A removed app must not open a stale menu");
            for (int failure : new int[] {1, 2}) {
                context.failure = failure;
                choose(AppActions.show(context, target, "Test app"), 0);
                choose(AppActions.show(context, target, "Test app"), 1);
            }
            activity.onBackPressed();
        });
    }

    private static void choose(AlertDialog dialog, int position) {
        dialog.getListView().performItemClick(null, position, position);
        dialog.dismiss();
    }

    private static void checkRows(View view) {
        if (view instanceof TextView && ((TextView) view).getCompoundDrawablesRelative()[0] instanceof AppIdenticon) {
            require(view.isLongClickable(), "App row must offer long-press actions");
            AccessibilityNodeInfo node = view.createAccessibilityNodeInfo();
            boolean labelled = false;
            for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
                if (action.getId() == AccessibilityNodeInfo.ACTION_LONG_CLICK
                    && android.text.TextUtils.equals("App options", action.getLabel())) labelled = true;
            }
            require(labelled, "App options need an accessible action label");
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) checkRows(group.getChildAt(i));
        }
    }

    private static View findDrawer(View view) {
        if (android.text.TextUtils.equals("Everything else", view.getContentDescription())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findDrawer(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class Fixture extends ContextWrapper {
        Intent opened;
        int failure;
        Fixture(Context context) { super(context); }
        @Override public void startActivity(Intent intent) {
            if (failure == 1) throw new ActivityNotFoundException();
            if (failure == 2) throw new SecurityException();
            opened = intent;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
