package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Runs exercisers one after another, each to its end, in the order given. */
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
