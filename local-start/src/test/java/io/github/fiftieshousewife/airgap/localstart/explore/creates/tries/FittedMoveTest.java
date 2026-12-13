package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A later try's value for a field the document lists constants for: the next constant not yet sent in its place, and
// no move once every constant was sent
class FittedMoveTest {

    @Test
    void sendsTheNextConstantInPlaceOfAMarkerAndStopsOnceEachWasSent() {
        final SentBody sent = new SentBody(new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 12),
                "test").of("POST /quotes", Collections.singletonList(Field.builder().name("role").type("string")
                .example("PAYER").allowed(Arrays.asList("PAYER", "PAYEE")).build())));

        final boolean moved = sent.moveTo("role", SentBody.State.FRESH, "ags157");
        final String role = sent.values().get("role");
        final boolean movedAgain = sent.moveTo("role", SentBody.State.PLAIN, "1");

        assertAll(
                () -> assertThat(moved).isTrue(),
                () -> assertThat(role).isEqualTo("PAYEE"),
                () -> assertThat(movedAgain).isFalse());
    }
}
