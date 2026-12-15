package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A service compares a value it was passed: named by the name its caller read the value by, through an interface;
// compared with a constant, the constant is offered; compared with a value the service holds, the name is reported
class ComparedByCallerTest {

    private static final String CODES = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.codes.";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static CodeValues values() throws URISyntaxException {
        return new CodeValues(new ClassPathFiles(Collections.singletonList(new File(ComparedByCallerTest.class
                .getProtectionDomain().getCodeSource().getLocation().toURI()))));
    }

    @Test
    void namesAComparedParameterByTheValueItsCallerPassed() throws URISyntaxException {
        final CodeValues values = values();
        assertAll(
                () -> assertThat(values.near(ThrownAt.of(CODES + "HeldCodes.requested:11"),
                        List.of(ThrownAt.of("org.example.Proxy.invoke:3"),
                                ThrownAt.of(CODES + "CodeResource.request:15")),
                        Set.of("deliveryMethod")))
                        .containsEntry("deliveryMethod", List.of("email")),
                () -> assertThat(values.near(ThrownAt.of(CODES + "HeldCodes.requested:11"), List.of(),
                        Set.of("deliveryMethod"))).isEmpty(),
                () -> assertThat(values.comparedWithValues(ThrownAt.of(CODES + "HeldCodes.validated:20"),
                        List.of(ThrownAt.of(CODES + "CodeResource.validate:19")), Set.of("token", "deliveryMethod")))
                        .containsExactly("token"));
    }
}
