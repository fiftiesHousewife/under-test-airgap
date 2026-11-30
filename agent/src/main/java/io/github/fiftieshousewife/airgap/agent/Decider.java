package io.github.fiftieshousewife.airgap.agent;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

/**
 * Decides each risky call: allowed, refused, or (in {@link Mode#REPORT} and {@link Mode#LOG}) let through and
 * reported; and records it. Calls inside this JVM, such as a test's connections to its own embedded server, are always
 * allowed, and recorded only in {@link Mode#LOG}, since test runners make thousands of them; that mode records each
 * call in detail too. Connections to another program on the machine are allowed and always recorded, since a tunnel
 * or a proxy there may pass them on to another machine; the build tool's own, to its own processes, are left alone.
 * A file write outside the project is refused only when the settings say {@code file_writes: refuse}; otherwise it's
 * reported.
 */
public final class Decider {

    private final Settings settings;
    private final Report report;
    private final ProjectFolders folders;
    private final CallLines lines;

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
            report.record(call(kind, target, context).outcome(outcome(refused, allowedBy)).allowedBy(allowedBy)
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
        if (settings.getAllowlist().allows(kind, target)) {
            return "settings";
        }
        if (context.getAllowances().allows(kind, target)) {
            return "test";
        }
        return target.isOnThisMachine() ? "this-machine" : null;
    }

    private String outcome(final boolean refused, final String allowedBy) {
        if (refused) {
            return "refused";
        }
        return allowedBy == null ? "reported" : "allowed";
    }

    // frames: a stack, innermost first
    // Returns the project's frame in it, or null if it has none
    String callerOf(final StackTraceElement... frames) {
        return lines.callerOf(frames);
    }

    private Call.CallBuilder call(final Kind kind, final Target target, final CallContext context) {
        return lines.line(kind, target, context);
    }

    // Returns the Spring profiles that mean production
    List<String> productionProfiles() {
        return settings.getProductionProfiles();
    }
}
