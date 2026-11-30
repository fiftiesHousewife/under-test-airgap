package io.github.fiftieshousewife.airgap.agent;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

/**
 * Decides each risky call: allowed (by the machine, the settings, the test or the project's baseline), refused, or
 * (in {@link Mode#REPORT} and {@link Mode#LOG}) let through and reported; and records it. Calls inside this JVM are
 * recorded only in {@link Mode#LOG}, which records each in detail; connections to another program on the machine are
 * allowed and recorded, except the build tool's own. File writes and native libraries are refused only when the
 * settings file says so.
 */
public final class Decider {

    private final Settings settings;
    private final Report report;
    private final ProjectFolders folders;
    private final CallLines lines;
    private final Baseline baseline;

    /**
     * A decider whose detailed lines carry the time from the system clock.
     *
     * @param settings the agent's settings
     * @param report where each call is recorded
     */
    public Decider(final Settings settings, final Report report) {
        this(settings, report, Clock.systemUTC());
    }

    /**
     * A decider.
     *
     * @param settings the agent's settings
     * @param report where each call is recorded
     * @param clock the time each detailed line carries
     */
    public Decider(final Settings settings, final Report report, final Clock clock) {
        this.settings = settings;
        this.report = report;
        this.lines = new CallLines(settings, new Callers(settings.getProject()), clock);
        this.folders = ProjectFolders.of(settings.getProjectFolders());
        this.baseline = Baseline.forRun(settings.getRun(), settings.getProjectFolders().get(0));
    }

    /**
     * Decides one call.
     *
     * @param kind the kind of call
     * @param target what it tried to reach
     * @param context the running test and its allowances
     * @return the exception to refuse the call with, or {@code null} to let it go ahead
     */
    public Throwable decide(final Kind kind, final Target target, final CallContext context) {
        if (unrecorded(target)) {
            return null;
        }
        final String allowedBy = allowedBy(kind, target, context);
        final boolean refused = allowedBy == null && refuses(kind);
        try {
            report.record(lines.line(kind, target, context).outcome(outcome(refused, allowedBy)).allowedBy(allowedBy)
                    .build());
        } catch (IOException unreported) {
            // A call nobody would know about must not happen, whatever the mode or allowlist says.
            return Refusals.forUnreportedCall(kind, target, unreported);
        }
        return refused ? Refusals.forCall(kind, target) : null;
    }

    // This JVM, and the build tool talking to its own processes, go ahead unrecorded, except in log mode.
    private boolean unrecorded(final Target target) {
        return settings.getMode() != Mode.LOG && (target.isLocal() || target.isOnThisMachine()
                && BuildTools.madeTheCall(settings.getRun(), new Throwable().getStackTrace()));
    }

    // Whether the settings refuse what they don't allow: every kind in refuse mode, but file writes and native
    // libraries only if the settings file asks.
    private boolean refuses(final Kind kind) {
        return settings.getMode() == Mode.REFUSE && settings.refuses(kind);
    }

    /**
     * Whether a call would be allowed, without recording anything.
     *
     * @param kind the kind of call
     * @param target what it would reach
     * @param context the running test and its allowances
     * @return true if the settings or the test allow it
     */
    public boolean allows(final Kind kind, final Target target, final CallContext context) {
        return allowedBy(kind, target, context) != null;
    }

    /**
     * Whether a class asking for a native library is the build tool's own, so its libraries go ahead unreported.
     *
     * @param className the class
     * @return true for Gradle's and Maven's own classes
     */
    public boolean isBuildToolsOwn(final String className) {
        return BuildTools.own(className, settings.getRun());
    }

    /**
     * Whether a write goes inside the project's folders, so it goes ahead unreported.
     *
     * @param path the path written, absolute
     * @return true inside the build's root, the temporary folder, the report's folder or a listed folder
     */
    public boolean isProjects(final String path) {
        return folders.contains(path);
    }

    // This JVM, which only the log mode records, is allowed always, and so is another program on the machine.
    private String allowedBy(final Kind kind, final Target target, final CallContext context) {
        if (target.isLocal()) {
            return "always";
        }
        final String listed = listedBy(kind, target, context);
        return listed == null && target.isOnThisMachine() ? "this-machine" : listed;
    }

    // The settings, the test's own allowance or the project's baseline, whichever lists the call first.
    private String listedBy(final Kind kind, final Target target, final CallContext context) {
        if (settings.getAllowlist().allows(kind, target)) {
            return "settings";
        }
        if (context.getAllowances().allows(kind, target)) {
            return "test";
        }
        return baseline.contains(kind, target) ? "baseline" : null;
    }

    private static String outcome(final boolean refused, final String allowedBy) {
        return refused ? "refused" : allowedBy == null ? "reported" : "allowed";
    }

    // frames: a stack, innermost first
    // Returns the project's frame in it, or null if it has none
    String callerOf(final StackTraceElement... frames) {
        return lines.callerOf(frames);
    }

    // Returns the Spring profiles that mean production
    List<String> productionProfiles() {
        return settings.getProductionProfiles();
    }
}
