package io.github.fiftieshousewife.airgap.testbench.starting;

import io.github.fiftieshousewife.airgap.agentapi.AgentCommandLine;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tells the agent in a start's command to skip Spring Security's password check, with its setting {@link #ANY}, when
 * the explorer's settings say {@code "passwords": "any"}: a request that changes the password of the user the
 * explorer logs in as, such as {@code POST /users/1/pwd}, would otherwise lock it out for the rest of the
 * run.
 */
public final class AgentPasswords {

    public static final String ANY = "passwords=any";

    private AgentPasswords() {
    }

    /**
     * @param any whether the explorer's settings say {@code "passwords": "any"}
     * @param command the start's command, with the agent's {@code -javaagent:} argument in it
     * @return the command, airgap's agent told to skip the password check if the settings say so, and any other
     *     agent, such as JaCoCo's, left as it was
     */
    public static List<String> in(final boolean any, final List<String> command) {
        if (!any) {
            return command;
        }
        return command.stream().map(argument -> AgentCommandLine.isAirgaps(argument) ? argument + ";" + ANY
                : argument)
                .collect(Collectors.toList());
    }
}
