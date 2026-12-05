package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.settings.Mode;

// Who allows a call, if anyone: the machine itself, always; the settings, the running test's own allowance, or the
// project's baseline, whichever lists it first; or another program on the machine. A target the settings file's never
// list names is allowed by nobody, and refused in every mode, whatever else lists it.
final class Permissions {

    private final Settings settings;
    private final Baseline baseline;
    private final Allowlist never;

    Permissions(final Settings settings, final Baseline baseline) {
        this.settings = settings;
        this.baseline = baseline;
        this.never = settings.getNever();
    }

    // What allows the call, or null for nothing
    String allowedBy(final Kind kind, final Target target, final CallContext context) {
        if (target.isLocal()) {
            return "always";
        }
        if (never.allows(kind, target)) {
            return null;
        }
        final String listed = listedBy(kind, target, context);
        return listed == null && target.isOnThisMachine() ? "this-machine" : listed;
    }

    // Whether a call nothing allows is refused: one the never list names, in every mode; any other in refuse mode,
    // but file writes and native libraries only if the settings file asks
    boolean refuses(final Kind kind, final Target target) {
        return never.allows(kind, target) || settings.getMode() == Mode.REFUSE && settings.refuses(kind);
    }

    // The settings, the test's own allowance or the project's baseline, whichever lists the call first
    private String listedBy(final Kind kind, final Target target, final CallContext context) {
        if (settings.getAllowlist().allows(kind, target)) {
            return "settings";
        }
        if (context.getAllowances().allows(kind, target)) {
            return "test";
        }
        return baseline.contains(kind, target) ? "baseline" : null;
    }
}
