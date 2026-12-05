package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import java.io.File;

// Who allows a call, if anyone: the machine itself, always; the settings, the running test's own allowance, or the
// project's baseline, whichever lists it first; or another program on the machine. A target the settings file's never
// list names is allowed by nobody, and refused in every mode, whatever else lists it.
final class Permissions {

    private final Settings settings;
    private final Baseline baseline;
    private final Allowlist never;
    private final String root;

    Permissions(final Settings settings, final Baseline baseline) {
        this.settings = settings;
        this.baseline = baseline;
        this.never = settings.getNever();
        this.root = settings.getProjectFolders().get(0) + File.separator;
    }

    // What allows the call, or null for nothing
    String allowedBy(final Kind kind, final Target target, final CallContext context) {
        if (target.isLocal()) {
            return "always";
        }
        if (lists(never, kind, target)) {
            return null;
        }
        final String listed = listedBy(kind, target, context);
        return listed == null && target.isOnThisMachine() ? "this-machine" : listed;
    }

    // Whether a call nothing allows is refused: one the never list names, in every mode; any other in refuse mode,
    // but file writes and native libraries only if the settings file asks
    boolean refuses(final Kind kind, final Target target) {
        return lists(never, kind, target) || settings.getMode() == Mode.REFUSE && settings.refuses(kind);
    }

    // The settings, the test's own allowance or the project's baseline, whichever lists the call first
    private String listedBy(final Kind kind, final Target target, final CallContext context) {
        if (lists(settings.getAllowlist(), kind, target)) {
            return "settings";
        }
        if (lists(context.getAllowances(), kind, target)) {
            return "test";
        }
        return baseline.contains(kind, target) ? "baseline" : null;
    }

    // Whether the list names the call's target, or, for a read under the build's root, its path from the root, as
    // file:config/application-local.properties names one file and no other of that name
    private boolean lists(final Allowlist list, final Kind kind, final Target target) {
        return list.allows(kind, target) || list.allows(kind, fromRoot(kind, target));
    }

    private Target fromRoot(final Kind kind, final Target target) {
        final String path = target.getName();
        return kind == Kind.FILE_READ && path.startsWith(root)
                ? Target.ofFile(path.substring(root.length()).replace(File.separatorChar, '/')) : target;
    }
}
