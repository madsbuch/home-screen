package dk.natmad.home;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

/** Package-level actions shared by home and the app drawer. */
final class AppActions {
    private AppActions() {}

    static AlertDialog show(Context context, String packageName, String label) {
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
        String[] options = builtIn ? new String[] {"App info"}
            : new String[] {"Uninstall", "App info"};
        return new AlertDialog.Builder(context)
            .setTitle(label)
            .setItems(options, (dialog, which) -> open(context, packageName, !builtIn && which == 0))
            .setNegativeButton("Cancel", null)
            .show();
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
