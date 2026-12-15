package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A field whose marker the application rejected, sent a value in its place, then left out: once it turns out needed,
// it is sent that value again, not the marker
class CorrectedValueTest {

    @Test
    void sendsAFieldLeftOutTheValueThatReplacedItsMarker() {
        final SentBody sent = new SentBody(new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 12),
                "test").of("POST /products", Collections.singletonList(Field.builder().name("locale")
                .type("string").build())));
        sent.moveTo("locale", SentBody.State.PLAIN, "en");
        sent.leaveOut("locale");

        sent.restored("locale");

        assertThat(sent.values()).containsEntry("locale", "en");
    }
}
