package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import java.time.Clock;
import java.time.Instant;

// A call's report line, before its outcome: what it reached, which JVM, thread and test, the project's line that made
// it, and what Spring knows. In log mode, the time, the target's detail and the whole stack as well; otherwise a
// trimmed stack.
final class CallLines {

    private final Settings settings;
    private final Callers callers;
    private final Clock clock;

    CallLines(final Settings settings, final Callers callers, final Clock clock) {
        this.settings = settings;
        this.callers = callers;
        this.clock = clock;
    }

    // frames: a stack, innermost first
    // Returns the project's frame in it, or null if it has none
    String callerOf(final StackTraceElement... frames) {
        final String caller = callers.caller(frames);
        return Callers.NO_PROJECT_FRAME.equals(caller) ? null : caller;
    }

    // Returns the line, for the decider to add its outcome to
    Call.CallBuilder line(final Kind kind, final Target target, final CallContext context) {
        final StackTraceElement[] frames = new Throwable().getStackTrace();
        final Call.CallBuilder call = described(target, context, frames).kind(kind);
        return settings.getMode() == Mode.LOG ? detailed(call, target, frames) : call.stack(callers.trimmed(frames));
    }

    private Call.CallBuilder detailed(final Call.CallBuilder call, final Target target,
            final StackTraceElement... frames) {
        return call.time(Instant.now(clock).toString()).detail(target.getDetail()).stack(callers.all(frames));
    }

    private Call.CallBuilder described(final Target target, final CallContext context,
            final StackTraceElement... frames) {
        return SpringGate.describe(Call.builder()
                .target(target.text())
                .proxy(target.getProxy())
                .run(settings.getRun())
                .javaVersion(System.getProperty("java.version", "unknown"))
                .test(context.getTest())
                .thread(Thread.currentThread().getName())
                .testThread(context.getTestThread())
                .testTags(context.getTags())
                .startedDuringTest(context.getStartedDuringTest())
                .startedDuringThread(context.getStartedDuringThread())
                .testsRunning(context.getTestsRunning())
                .caller(callerOrCarried(frames)), target);
    }

    // The project's frame on this thread, or else the one a handed-over task carries.
    private String callerOrCarried(final StackTraceElement... frames) {
        final String caller = callers.caller(frames);
        final String carried = HandOver.carriedCaller();
        return Callers.NO_PROJECT_FRAME.equals(caller) && carried != null ? carried : caller;
    }
}
