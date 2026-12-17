package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NamedCreatesTest {

    @Test
    @DisplayName("A named create runs with the creates its path is under, and with no other")
    void runsTheNamedCreateWithItsParents() {
        assertThat(Stream.of("POST /loans", "POST /loans/{loanId}/charges", "POST /loansx", "GET /loans",
                "POST /clients")
                .filter(create -> NamedCreates.isUnder("POST /loans/{loanId}/charges", create)))
                .containsExactly("POST /loans", "POST /loans/{loanId}/charges");
    }
}
