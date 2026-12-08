package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A parameter's value is the first its operation's prose writes as name=value, in an example request or in backticks,
// and never one written under a longer name that ends with it.
class ProseValuesTest {

    @Test
    void readsTheFirstValueTheProseWritesForTheName() {
        final String prose = "In case of command=`undo`: undoes it. Example Requests: centers/template?"
                + "subofficeId=7&officeId=2 or command='approve'";
        assertAll(
                () -> assertThat(ProseValues.of(prose, "command")).isEqualTo("undo"),
                () -> assertThat(ProseValues.of(prose, "officeId")).isEqualTo("2"),
                () -> assertThat(ProseValues.of(prose, "staffId")).isEmpty(),
                () -> assertThat(ProseValues.of(prose, "")).isEmpty());
    }
}
