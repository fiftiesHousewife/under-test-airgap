package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BodyReadsTest {

    private static final Lookup SIGNED_IN_USER = read("m_appuser", "1");
    private static final Lookup OFFICE = read("m_office", "2");

    @Test
    void leavesOutARowReadInATryWhoseBodySentNoFieldItsValue() {
        final BodyReads reads = new BodyReads();
        reads.of(outcome(Collections.singletonMap("name", "Head office"), SIGNED_IN_USER));
        final Map<String, String> body = Collections.singletonMap("officeId", "1");
        final Map<String, String> other = Collections.singletonMap("officeId", "2");
        assertAll(() -> assertThat(reads.of(outcome(body, SIGNED_IN_USER))).isEmpty(),
                () -> assertThat(reads.of(outcome(other, SIGNED_IN_USER, OFFICE))).containsExactly(OFFICE));
    }

    private static TryOutcome outcome(final Map<String, String> body, final Lookup... reads) {
        return TryOutcome.builder().status(403).body(body).reads(Arrays.asList(reads)).build();
    }

    private static Lookup read(final String table, final String id) {
        return Lookup.builder().table(table).column("id").value(id).found(true).build();
    }
}
