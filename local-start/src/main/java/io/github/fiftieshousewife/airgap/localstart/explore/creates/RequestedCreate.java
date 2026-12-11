package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Map;
import java.util.function.Function;
import lombok.Builder;

/**
 * A create sent to the application: each try's body sent, its SQL read, and the next try chosen by the rules (see
 * {@link CreateTries}), until the tries end or wait on a lookup.
 */
@Builder
public final class RequestedCreate implements CreateRun {

    private final String route;
    private final CreateTries tries;
    private final Function<Map<String, String>, TrySent> sender;
    private final TryReading reading;

    @Override
    public String name() {
        return route;
    }

    @Override
    public Next run() {
        Next next = Next.send(tries.body());
        while (next.getStep() == Next.Step.SEND) {
            next = tries.after(reading.of(sender.apply(next.getBody()), tries.markers()));
        }
        return next;
    }
}
