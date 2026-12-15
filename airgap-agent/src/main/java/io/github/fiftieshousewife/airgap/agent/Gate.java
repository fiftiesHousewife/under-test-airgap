package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.junit4.JUnit4Names;
import java.net.InetSocketAddress;

/**
 * Where every hook sends its call. The hooks are copied into the JDK's own methods, so this class is loaded by the
 * bootstrap class loader and its methods are public. Each check is ignored while the agent itself is deciding (so its
 * own work can't trigger a check), and before the gate is open. The methods that would let a call through unchecked
 * ({@link #open}, {@link #ownWork}, {@link #setProbing}, {@link #allowForThread}) refuse a caller outside airgap's
 * own packages.
 *
 * <p>The network hooks go through {@link io.github.fiftieshousewife.airgap.agent.network.NetworkGate NetworkGate},
 * which decides here. The JUnit listener and extension (a separate jar) call {@link #enterTest}, {@link #leaveTest},
 * {@link #allowForThread} and {@link #isAllowed} by reflection, so a project without the agent attached just runs.</p>
 */
public final class Gate {

    private static final ThreadLocal<int[]> DECIDING = ThreadLocal.withInitial(() -> new int[1]);
    private static final ThreadLocal<Kind> PROBING = new ThreadLocal<>();
    private static final OwnWork OWN_WORK = new OwnWork();
    private static volatile Decider decider;

    private Gate() {
    }

    /** Thrown, only while the self-check probes a hook, to show the hook was reached, and which kind of hook. */
    public static final class Reached extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final Kind kind;

        public Reached(final Kind kind) {
            super("airgap agent self-check: hook reached", null, false, false);
            this.kind = kind;
        }

        public Kind getKind() {
            return kind;
        }
    }

    /** @return whether the agent is deciding a call, or doing its own work (counted, as it nests), on this thread */
    public static boolean isDeciding() {
        return DECIDING.get()[0] > 0;
    }

    // What marks the agent's own work on a thread, for the agent's own code alone
    public static OwnWork ownWork() {
        GateCallers.requireAirgaps("Gate.ownWork");
        return OWN_WORK;
    }

    static void decidingStarts() {
        DECIDING.get()[0]++;
    }

    static void decidingEnds() {
        DECIDING.get()[0]--;
    }

    // The decider, or null before the gate is open
    public static Decider currentDecider() {
        return decider;
    }

    // Opens the gate with the decider that judges each call from now on; null closes it
    public static void open(final Decider opened) {
        GateCallers.requireAirgaps("Gate.open");
        decider = opened;
    }

    // Puts this thread in probing mode for a kind of hook, or, with null, takes it out
    public static void setProbing(final Kind kind) {
        GateCallers.requireAirgaps("Gate.setProbing");
        PROBING.set(kind);
    }

    // A test (class.method), or a test class's set-up, starts on this thread, inside any running there.
    public static void enterTest(final String test) {
        RunningTests.enter(test);
    }

    // A JUnit 4 test starts on this thread, as JUnit 4's notifier reports it, by its description.
    public static void enterJUnit4Test(final String description) {
        RunningTests.enter(JUnit4Names.testName(description));
    }

    /** @return the test running on this thread, or {@code null} */
    public static String currentTest() {
        return RunningTests.current();
    }

    /** The test or test class on this thread has finished, here and in every thread it started. */
    public static void leaveTest() {
        RunningTests.leave();
    }

    // Adds allowlist entries for the rest of the test, on this and its threads.
    public static void allowForThread(final String... targets) {
        GateCallers.requireAirgaps("Gate.allowForThread");
        RunningTests.allow(targets);
    }

    /**
     * Whether a host and port would be allowed on this thread now, without making any call.
     *
     * @param host the name or address a connection would go to
     * @return true if the settings or the running test allow it, or it's the machine itself */
    public static boolean isAllowed(final String host, final int port) {
        final Target target = Target.ofAddress(InetSocketAddress.createUnresolved(host, port));
        final Decider current = decider;
        return target.isLocal() || current != null && current.allows(Kind.TCP, target, RunningTests.context());
    }

    // While probing, stops the call; a library, exit or file write met probing another kind is the JDK's own.
    public static void stopIfProbing(final Kind kind) {
        final Kind probing = PROBING.get();
        if (probing != null && (probing == kind || !kind.isTheJdksOwnWork())) {
            throw new Reached(kind);
        }
    }

    public static void check(final Kind kind, final Target target) {
        final Throwable refusal = refusal(kind, target);
        if (refusal != null) {
            Gate.<RuntimeException>sneakyThrow(refusal);
        }
    }

    // Decides a call, for the hooks in the application's own classes, such as TIBCO Rendezvous's.
    // Returns what to throw if the call is refused, or null if it may go ahead
    public static Throwable refusal(final Kind kind, final Target target) {
        stopIfProbing(kind);
        final Decider current = decider;
        if (current == null || isDeciding()) {
            return null;
        }
        decidingStarts();
        try {
            return current.decide(kind, target, RunningTests.context());
        } finally {
            decidingEnds();
        }
    }

    @SuppressWarnings("unchecked")
    public static <T extends Throwable> void sneakyThrow(final Throwable thrown) throws T {
        throw (T) thrown;
    }
}
