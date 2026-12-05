package io.github.fiftieshousewife.airgap.agent.system;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.Target;
import java.util.List;

/** Where the process and exit hooks send their calls. Loaded by the bootstrap class loader, like {@link Gate}. */
public final class SystemGate {

    private SystemGate() {
    }

    // A program is being started, with the command and arguments given. An empty command starts nothing: the JDK
    // fails it itself, as it always does.
    public static void process(final List<String> command) {
        if (command != null && !command.isEmpty()) {
            Gate.check(Kind.PROCESS, Target.ofCommand(command));
        }
    }

    /**
     * The JVM is being ended. Checked only while a test is running on this thread, so test runners and build tools
     * end their JVMs as usual.
     *
     * @param method {@code exit} or {@code halt}
     * @param status the exit status the JVM would end with
     */
    public static void exit(final String method, final int status) {
        Gate.stopIfProbing(Kind.EXIT);
        if (Gate.currentTest() != null) {
            Gate.check(Kind.EXIT, Target.ofExit(method, status));
        }
    }
}
