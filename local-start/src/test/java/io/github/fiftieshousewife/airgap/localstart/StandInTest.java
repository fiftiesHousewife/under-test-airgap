package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The build's log shows every stand-in's value but a password's.
class StandInTest {

    @Test
    void hidesAnyPassword() {
        final StandIn standIn = new StandIn("s3cret", "stands in for system ledger");
        assertAll(
                () -> assertThat(standIn.shownAs("spring.datasource.password")).isEqualTo(StandIn.HIDDEN),
                () -> assertThat(standIn.shownAs("DB_PASSWORD")).isEqualTo(StandIn.HIDDEN),
                () -> assertThat(standIn.shownAs("tenantPassword")).isEqualTo(StandIn.HIDDEN),
                () -> assertThat(standIn.shownAs("spring.datasource.username")).isEqualTo("s3cret"));
    }
}
