package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The command that checks a database's statements in H2 (the dialects module's statement check): the start's own java,
 * with the agent's jar, which carries the dialects module, and H2 on its class path. Not under the agent: the agent's
 * classes sit where JDBC's can't be seen, and the check runs nothing the start didn't (see the check itself). The
 * check, {@code CHECK}, is named rather than referred to, since it runs with H2 and the loop doesn't.
 */
public final class CheckCommand {

    public static final String CHECK = "io.github.fiftieshousewife.airgap.dialects.cases.StatementCheck";

    private CheckCommand() {
    }

    /**
     * @param start the start's command: its java first, its {@code -javaagent:} among its options
     * @param h2 H2's jars
     * @return the check's command, without its arguments; empty if the start has no airgap agent or there is no H2
     */
    public static List<String> of(final List<String> start, final List<File> h2) {
        final String agent = agentJar(start);
        if (agent == null || h2.isEmpty() || start.isEmpty()) {
            return Collections.emptyList();
        }
        final StringBuilder classPath = new StringBuilder(agent);
        h2.forEach(jar -> classPath.append(File.pathSeparator).append(jar.getAbsolutePath()));
        final List<String> command = new ArrayList<>();
        command.add(start.get(0));
        command.add("-cp");
        command.add(classPath.toString());
        command.add(CHECK);
        return command;
    }

    // The jar of the airgap agent the start attaches, or null
    private static String agentJar(final List<String> start) {
        for (final String part : start) {
            if (part.startsWith("-javaagent:") && part.contains("airgap-agent")) {
                return jarOf(part);
            }
        }
        return null;
    }

    // The jar a -javaagent: option names, without the agent's options after =
    private static String jarOf(final String option) {
        final int options = option.indexOf('=');
        return option.substring("-javaagent:".length(), options < 0 ? option.length() : options);
    }
}
