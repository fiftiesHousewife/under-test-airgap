package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// An item a 400 named, sent alone: a 400 settles it rejected, as does any other failing status once it comes again; a
// first 404 sends it again, and a 2xx then shows it was rejected only beside another
class SuspectTest {

    private static final List<String> GROUP = Collections.singletonList("groupId");
    private static final List<List<String>> OTHERS = Arrays.asList(Collections.singletonList("externalId"),
            Collections.singletonList("noteText"));

    @Test
    void anItemSentAloneIsRejectedByA400AtOnceOrByAnotherFailingStatusThatComesAgain() {
        final Suspect byA400 = new Suspect(GROUP, OTHERS);
        byA400.after(400);
        final Suspect byA403 = new Suspect(GROUP, OTHERS);
        byA403.after(403);
        final boolean afterOne = byA403.isSettled();
        final List<String> sentAgain = byA403.adding();
        byA403.after(403);
        assertAll(
                () -> assertThat(byA400.isRejected()).isTrue(),
                () -> assertThat(afterOne).isFalse(),
                () -> assertThat(sentAgain).isEqualTo(GROUP),
                () -> assertThat(byA403.isSettled()).isTrue(),
                () -> assertThat(byA403.isRejected()).isTrue());
    }

    @Test
    void aFirstFailureOtherThanA400SendsTheItemAgainAndA2xxThenShowsItIsNotRejectedAlone() {
        final Suspect suspect = new Suspect(GROUP, OTHERS);
        suspect.after(404);
        suspect.after(200);
        assertAll(
                () -> assertThat(suspect.isRejected()).isFalse(),
                () -> assertThat(suspect.adding()).containsExactly("groupId", "externalId"));
    }
}
