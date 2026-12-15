package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class AttemptsTest {

    private static final Outcome FINISHED = new Outcome(true, "finished", Collections.emptyList(),
            Collections.emptyMap(), Collections.emptyList());

    private static Outcome stoppedAtUnknownSystem() {
        return new Outcome(false, "stopped", Collections.emptyList(), Collections.emptyMap(),
                Collections.singletonList(new CallToUnknownSystem("tcp", "orders.example.invalid:1521",
                        Collections.emptyList(), null, false)));
    }

    private static final class Scripted implements Attempts.Attempt {

        private final List<Outcome> outcomes;
        private final List<String> made;
        private final boolean choosesSomething;

        Scripted(final List<Outcome> outcomes, final List<String> made, final boolean choosesSomething) {
            this.outcomes = outcomes;
            this.made = made;
            this.choosesSomething = choosesSomething;
        }

        @Override
        public Outcome attempt() {
            made.add("attempt");
            return outcomes.remove(0);
        }

        @Override
        public Attempts.Attempt withChosenFor(final List<CallToUnknownSystem> calls) {
            made.add("chose for " + calls.get(0).getTarget());
            return choosesSomething ? this : null;
        }
    }

    @Test
    void attemptsAgainWithWhatWasChosenUntilTheLoopFinishes() throws IOException, InterruptedException {
        final List<String> made = new ArrayList<>();
        final List<Outcome> outcomes = new ArrayList<>(Arrays.asList(stoppedAtUnknownSystem(), FINISHED));
        final Outcome ended = Attempts.untilNothingMoreChosen(new Scripted(outcomes, made, true));
        assertAll(
                () -> assertThat(ended.isFinished()).isTrue(),
                () -> assertThat(made).containsExactly("attempt", "chose for orders.example.invalid:1521",
                        "attempt"));
    }

    @Test
    void stopsWhenNothingIsChosenAndAfterFiveAttemptsAgain() throws IOException, InterruptedException {
        final Outcome stopped = stoppedAtUnknownSystem();
        final List<String> nothingChosen = new ArrayList<>();
        Attempts.untilNothingMoreChosen(new Scripted(new ArrayList<>(Collections.singletonList(stopped)),
                nothingChosen, false));
        final List<String> alwaysChosen = new ArrayList<>();
        final List<Outcome> sixStops = new ArrayList<>(Collections.nCopies(6, stopped));
        final Outcome ended = Attempts.untilNothingMoreChosen(new Scripted(sixStops, alwaysChosen, true));
        assertAll(
                () -> assertThat(nothingChosen).containsExactly("attempt", "chose for orders.example.invalid:1521"),
                () -> assertThat(alwaysChosen).filteredOn("attempt"::equals).hasSize(6),
                () -> assertThat(ended.isFinished()).isFalse());
    }
}
