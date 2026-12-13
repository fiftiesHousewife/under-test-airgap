package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.util.Arrays;
import java.util.Optional;

// The scheduler, started or stopped by a command in the query and with no body: the document lists the command's
// values only in its response's description, and any other value is a 400 naming the value
final class Scheduler {

    private Scheduler() {
    }

    static Response command(final String query) {
        final String command = Optional.ofNullable(query).flatMap(each -> Arrays.stream(each.split("&"))
                .filter(pair -> pair.startsWith("command=")).map(pair -> pair.substring("command=".length()))
                .findFirst()).orElse(null);
        return "start".equals(command) || "stop".equals(command) ? Response.ok(1)
                : Response.unsupportedValue("command", command);
    }
}
