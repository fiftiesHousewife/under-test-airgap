package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PassingValueLinesTest {

    private static final Guard GUARD = Guard.builder().entity("a.Client").table("m_client").method("isNotActive")
            .descriptor("()Z").passes(false).candidates(Arrays.asList(300, "ACTIVE")).build();

    @Test
    void sendsTheCheckAndTheFieldAndReadsThemBackAsTheTrialIsAsked() {
        final List<Object> asked = new ArrayList<>();
        final String answer = PassingValueLines.answer(PassingValueLines.question(GUARD, "status"), (guard, field) -> {
            asked.addAll(Arrays.asList(guard.getEntity(), guard.getMethod(), guard.isPasses(), field,
                    guard.getCandidates()));
            return Optional.of("300");
        });

        assertAll(
                () -> assertThat(asked).containsExactly("a.Client", "isNotActive", false, "status",
                        Arrays.asList(300.0, "ACTIVE")),
                () -> assertThat(PassingValueLines.valueIn(answer)).contains("300"));
    }

    @Test
    void sendsThatTrueIsWhatPasses() {
        final List<Boolean> passes = new ArrayList<>();
        final String question = PassingValueLines.question(GUARD.toBuilder().passes(true).build(), "status");
        PassingValueLines.answer(question, (guard, ignoredField) -> {
            passes.add(guard.isPasses());
            return Optional.empty();
        });

        assertThat(passes).containsExactly(true);
    }

    @Test
    void readsNoValueFromAnAnswerWithNone() {
        assertThat(PassingValueLines.valueIn(PassingValueLines.answer(PassingValueLines.question(GUARD, "status"),
                (ignoredGuard, ignoredField) -> Optional.empty()))).isEmpty();
    }

    @Test
    void readsNoValueFromAnAnswerThatIsNotAnObjectWithText() {
        assertAll(
                () -> assertThat(PassingValueLines.valueIn("[]")).isEmpty(),
                () -> assertThat(PassingValueLines.valueIn("{\"value\":300}")).isEmpty());
    }
}
