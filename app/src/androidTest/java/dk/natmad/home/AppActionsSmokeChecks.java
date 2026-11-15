package dk.natmad.home;

import android.app.Activity;
import android.app.Dialog;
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
        Fixture context = new Fixture(activity);
        String target = activity.getPackageName();
        test.runOnMainSync(() -> {
            require(activity.checkSelfPermission("android.permission.REQUEST_DELETE_PACKAGES")
                == PackageManager.PERMISSION_GRANTED, "Uninstall request permission is missing");
            activity.onBackPressed();
            ViewGroup root = activity.findViewById(android.R.id.content);
            checkRows(root);
            findDrawer(root).performClick();
            checkRows(root);

            show(context, target, "Test app");
        });
        // Dialog.show() attaches the window, but accessibility nodes are not fully
        // populated until its first layout. Let the real UI traversal finish.
        test.waitForIdleSync();
        test.runOnMainSync(() -> {
            Dialog dialog = context.activeDialog;
            TextView title = dialog.findViewById(R.id.app_actions_title);
            require(title != null && "Test app".contentEquals(title.getText()),
                "App options must identify the selected app");
            checkAction(dialog, R.id.app_actions_info);
            checkAction(dialog, R.id.app_actions_uninstall);
            checkAction(dialog, R.id.app_actions_cancel);
            choose(dialog, R.id.app_actions_cancel);
            require(context.opened == null, "Cancel must not launch anything");

            dialog = show(context, target, "Test app");
            dialog.onBackPressed();
            require(!dialog.isShowing() && context.opened == null,
                "Back must dismiss app options without launching anything");

            dialog = show(context, target, "Test app");
            choose(dialog, R.id.app_actions_uninstall);
            require(Intent.ACTION_UNINSTALL_PACKAGE.equals(context.opened.getAction()),
                "Uninstall must open Android confirmation");
            require(("package:" + target).equals(context.opened.getDataString()),
                "Uninstall must target the selected package");
            require(context.opened.getComponent() == null, "Do not hardcode a vendor uninstaller");
            dialog = show(context, target, "Test app");
            choose(dialog, R.id.app_actions_info);
            require(Settings.ACTION_APPLICATION_DETAILS_SETTINGS.equals(context.opened.getAction())
                && ("package:" + target).equals(context.opened.getDataString()), "App info targets wrong app");

            show(context, "android", "Android");
        });
        test.waitForIdleSync();
        test.runOnMainSync(() -> {
            Dialog dialog = context.activeDialog;
            require(dialog.findViewById(R.id.app_actions_uninstall) == null,
                "Built-in apps must offer Settings instead of removal");
            checkAction(dialog, R.id.app_actions_info);
            choose(dialog, R.id.app_actions_info);
            require(Settings.ACTION_APPLICATION_DETAILS_SETTINGS.equals(context.opened.getAction())
                && "package:android".equals(context.opened.getDataString()),
                "Built-in app info must target the selected app");
            require(AppActions.show(context, "dk.natmad.missing.test.app", "Missing") == null,
                "A removed app must not open a stale menu");
            for (int failure : new int[] {1, 2}) {
                context.failure = failure;
                choose(show(context, target, "Test app"), R.id.app_actions_uninstall);
                require(context.opened == null, "A failed uninstall must not launch another action");
                choose(show(context, target, "Test app"), R.id.app_actions_info);
                require(context.opened == null, "Failed app info must not launch another action");
            }
            activity.onBackPressed();
        });
    }

    private static Dialog show(Fixture context, String packageName, String label) {
        context.opened = null;
        context.activeDialog = AppActions.show(context, packageName, label);
        require(context.activeDialog != null && context.activeDialog.isShowing(),
            "App options must open for an installed app");
        return context.activeDialog;
    }

    private static void choose(Dialog dialog, int actionId) {
        View action = dialog.findViewById(actionId);
        require(action != null && action.performClick(), "Requested app action is unavailable");
        require(!dialog.isShowing(), "Choosing an action must dismiss app options");
    }

    private static void checkAction(Dialog dialog, int actionId) {
        View action = dialog.findViewById(actionId);
        require(action != null && action.isEnabled() && action.isClickable() && action.isFocusable(),
            "App actions must be available to touch and keyboard users");
        require(action.isLaidOut() && action.getWidth() > 0 && action.getHeight() > 0,
            "App action accessibility must be checked after the visible sheet is laid out");
        AccessibilityNodeInfo node = action.createAccessibilityNodeInfo();
        require(node.isClickable() && node.isFocusable()
            && "android.widget.Button".contentEquals(node.getClassName()),
            "App actions must be exposed as accessible buttons: class=" + node.getClassName()
                + ", clickable=" + node.isClickable() + ", focusable=" + node.isFocusable());
        require(!android.text.TextUtils.isEmpty(node.getText())
            || !android.text.TextUtils.isEmpty(node.getContentDescription()),
            "App actions need an accessible label");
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
        Dialog activeDialog;
        int failure;
        Fixture(Context context) { super(context); }
        @Override public void startActivity(Intent intent) {
            require(activeDialog == null || !activeDialog.isShowing(),
                "Dismiss app options before opening another activity");
            if (failure == 1) throw new ActivityNotFoundException();
            if (failure == 2) throw new SecurityException();
            opened = intent;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
