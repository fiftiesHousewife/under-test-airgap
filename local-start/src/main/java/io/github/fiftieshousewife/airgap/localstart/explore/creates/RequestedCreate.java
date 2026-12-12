package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.Builder;

/**
 * A create sent to the application: each try's body sent, its SQL read, and the next try chosen by the rules (see
 * {@link CreateTries}), until the tries end or wait on a lookup. A try that failed on a check a row's state can pass
 * is sent again once the row is in that state (see {@link GuardStates}).
 */
@Builder
public final class RequestedCreate implements CreateRun {

    private final String route;
    private final CreateTries tries;
    private final Function<Map<String, String>, TrySent> sender;
    private final TryReading reading;
    @Builder.Default
    private final Predicate<TryOutcome> states = ignored -> false;
    @Builder.Default
    private final Function<Fault, Map<String, String>> nullKeys = ignored -> Collections.emptyMap();

    @Override
    public String name() {
        return route;
    }

    @Override
    public Next run() {
        Next next = Next.send(tries.body());
        while (next.getStep() == Next.Step.SEND) {
            final TrySent sent = sender.apply(next.getBody());
            final TryOutcome read = reading.of(sent, tries.traced());
            final Map<String, String> missing = new LinkedHashMap<>(sent.getMissing());
            if (read.getFault() != null) {
                nullKeys.apply(read.getFault()).forEach(missing::putIfAbsent);
            }
            final TryOutcome outcome = read.toBuilder().missing(missing).build();
            next = states.test(outcome) ? next : tries.after(outcome);
        }
        return next;
    }
}
