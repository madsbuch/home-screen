package dk.natmad.home;

/** Edit this ordered list, rebuild, and reinstall to change the home screen. */
public final class HomeApps {
    private HomeApps() {}

    // Each row is one home slot. The first launchable package in the row wins.
    // App names are read from Android, not configured here.
    public static final String[][] PACKAGES = {
        {"dk.madsbuch.relay", "dk.madsbuch.relay.dev"},
        {"dk.rejsekort.digitalrejsekort"},
        {"com.madsbuch.learnpolish"},
        {"com.madsbuch.tally"},
        {"com.varg.workout"},
        {"com.madsbuch.commonplace", "com.madsbuch.commonplace.dev"}
    };
}
