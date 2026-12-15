package io.github.fiftieshousewife.airgap.localstart.starting;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.shared.AgentCommandLine;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Names, in the agent's {@code never} setting in a start's command, the addresses of each system the loop's settings
 * keep refused. The agent blocks a call to one of them even on this machine, where it would otherwise allow the call,
 * so a kept-refused system listening on a local port, such as a mail server, stays blocked.
 */
public final class AgentNever {

    private AgentNever() {
    }

    /**
     * @param settings the loop's settings, with its systems
     * @param command the start's command, with the agent's {@code -javaagent:} argument in it
     * @return the command, airgap's agent given the kept-refused systems' addresses, and any other agent left as it was
     */
    public static List<String> in(final LocalStartSettings settings, final List<String> command) {
        final List<String> addresses = settings.getSystems().stream().filter(ExternalSystem::isKeptRefused)
                .flatMap(system -> system.getAddresses().stream()).collect(Collectors.toList());
        if (addresses.isEmpty()) {
            return command;
        }
        final String setting = "never=" + String.join(",", addresses);
        AgentCommandLine.requireOneSetting(setting);
        return command.stream().map(argument -> AgentCommandLine.isAirgaps(argument) ? argument + ";" + setting
                : argument)
                .collect(Collectors.toList());
    }
}
