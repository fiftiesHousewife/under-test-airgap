package io.github.fiftieshousewife.airgap.agent;

// Who called one of the gate's entry points that only the agent's own code, and its JUnit part, may call: the ones
// that would let a call through unchecked. The gate's methods are public because the hooks are copied into the JDK's
// classes, so any code in the JVM can name them; an old test that did so by accident would switch the agent off
// without a word. The caller is the nearest class on the stack that isn't the gate or the JDK's reflection, and it
// must be in airgap's packages. Code written to get round the agent can still do so, by naming its class as one of
// airgap's: the agent guards against accidents, not against that.
final class GateCallers {

    static final String AIRGAPS = "io.github.fiftieshousewife.airgap.";
    private static final String[] PASSED_OVER = {
        "java.lang.reflect.", "java.lang.invoke.", "sun.reflect.", "jdk.internal.reflect.",
    };

    private GateCallers() {
    }

    // what: the entry point, for the message
    static void requireAirgaps(final String what) {
        final String caller = callerIn(new Throwable().getStackTrace());
        if (caller != null && !caller.startsWith(AIRGAPS)) {
            throw new IllegalStateException("airgap: " + what + " is for the agent's own code, not " + caller);
        }
    }

    // The nearest class that isn't the gate, this class or reflection; null when there is none
    static String callerIn(final StackTraceElement... stack) {
        for (final StackTraceElement frame : stack) {
            if (!isPassedOver(frame.getClassName())) {
                return frame.getClassName();
            }
        }
        return null;
    }

    private static boolean isPassedOver(final String name) {
        if (name.equals(GateCallers.class.getName()) || name.equals(Gate.class.getName())) {
            return true;
        }
        for (final String reflection : PASSED_OVER) {
            if (name.startsWith(reflection)) {
                return true;
            }
        }
        return false;
    }
}
