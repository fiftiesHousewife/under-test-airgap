package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import org.junit.jupiter.api.Test;

// A coverage chop keeps a rejection only once a control, a 2xx's fields with nothing added, gets a 2xx again. A
// control that fails ends the chop with nothing kept, as a request that clashes with the row its first 2xx made fails
// whatever is added; and a server error is never kept as a rejection
class CoverageChopControlTest {

    private final Covering run = new Covering();

    @Test
    void aFieldRejectedAloneIsKeptOnlyOnceTheControlGetsA2xx() {
        final BinaryChops chops = run.covering(sent -> sent.contains("noteText") ? Covering.rejecting("noteText")
                : Covering.CREATED);
        assertAll(
                () -> assertThat(run.statuses).containsExactly(400, 400, 200, 200),
                () -> assertThat(chops.rejected(Covering.ROUTE))
                        .containsExactly(Collections.singletonList("noteText")));
    }

    @Test
    void keepsNothingAndEndsWhenEveryTryAfterTheFirst2xxClashesWithTheRowItMade() {
        final BinaryChops chops = run.covering(ignoredSent -> Covering.response(400,
                "{\"type\": \"email-already-used\"}"));
        assertAll(
                () -> assertThat(chops.rejected(Covering.ROUTE)).isEmpty(),
                () -> assertThat(chops.apart(Covering.ROUTE)).isEmpty(),
                () -> assertThat(chops.isOn(Covering.ROUTE)).isFalse());
    }

    @Test
    void aServerErrorIsNeverKeptAsARejection() {
        final BinaryChops chops = run.covering(sent -> sent.contains("externalId")
                ? Covering.response(500, "{\"detail\": \"Failure during data access\"}") : Covering.CREATED);
        assertAll(
                () -> assertThat(chops.rejected(Covering.ROUTE)).isEmpty(),
                () -> assertThat(run.covered).containsExactlyElementsOf(Covering.allBut("externalId")));
    }
}
