package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Exercisers run one after another once a start is ready: the project's exercise, then the explorer, so pages showing
 * what the exercise made (a user, a room, an order) have something to show when the explorer reaches them.
 */
public final class InTurn implements Exerciser {

    private final List<Exerciser> each;

    private InTurn(final List<Exerciser> each) {
        this.each = each;
    }

    /**
     * @param exercisers those to run, in turn; a null is left out
     * @return one exerciser running them in turn; null if none is given
     */
    public static Exerciser of(final List<Exerciser> exercisers) {
        final List<Exerciser> given = exercisers.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));
        return given.isEmpty() ? null : new InTurn(given);
    }

    @Override
    public void run() throws IOException, InterruptedException {
        for (final Exerciser exerciser : each) {
            exerciser.run();
        }
    }
}
