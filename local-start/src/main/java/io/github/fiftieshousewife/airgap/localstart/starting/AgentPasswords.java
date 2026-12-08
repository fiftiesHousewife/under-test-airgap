package io.github.fiftieshousewife.airgap.localstart.starting;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Tells the agent in a start's command to skip Spring Security's password check, with its setting {@link #ANY}, when
 * the explorer's settings say {@code "passwords": "any"}: a request that changes the password of the user the
 * explorer logs in as, such as Fineract's {@code POST /users/1/pwd}, would otherwise lock it out for the rest of the
 * run.
 */
public final class AgentPasswords {

    public static final String ANY = "passwords=any";

    private AgentPasswords() {
    }

    /**
     * @param any whether the explorer's settings say {@code "passwords": "any"}
     * @param command the start's command, with the agent's {@code -javaagent:} argument in it
     * @return the command, its agent told to skip the password check if the settings say so
     */
    public static List<String> in(final boolean any, final List<String> command) {
        if (!any) {
            return command;
        }
        return command.stream().map(argument -> argument.startsWith("-javaagent:") ? argument + ";" + ANY : argument)
                .collect(Collectors.toList());
    }
}
