package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// The headers the small lending API's filters read by a constant name: its two-factor filter's token header, and not
// the request id the API reads outside a filter
class FilterHeadersTest {

    @Test
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    void readsTheHeadersTheApplicationsFiltersReadByAConstantName() throws URISyntaxException {
        final File classes = new File(SmallLending.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        assertAll(
                () -> assertThat(new FilterHeaders(Collections.singletonList(classes)).of(SmallLending.class.getName()))
                        .contains("Lending-TFA-Token").doesNotContain("X-Airgap-Request"),
                () -> assertThat(FilterHeaders.place("org.example.lending.ServerApplication"))
                        .isEqualTo("org/example/lending"),
                () -> assertThat(FilterHeaders.place("Main")).isEqualTo("Main"));
    }
}
