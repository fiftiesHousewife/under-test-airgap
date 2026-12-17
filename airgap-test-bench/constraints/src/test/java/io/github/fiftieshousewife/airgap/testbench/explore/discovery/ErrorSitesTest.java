package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ErrorSitesTest {

    @Test
    @DisplayName("A throw is an error site")
    void findsAThrow() throws IOException {
        assertThat(new ErrorSites(Collections.emptySet()).in(FixtureMethods.method("TermValidator", "named")))
                .hasSize(1);
    }

    @Test
    @DisplayName("Creating an object of the type the application gathers its errors in is an error site")
    void findsAnErrorGathered() throws IOException {
        assertThat(new ErrorSites(Collections.singleton(FixtureMethods.FIXTURE + "TermError"))
                .in(FixtureMethods.method("TermValidator", "gathered"))).hasSize(1);
    }
}
