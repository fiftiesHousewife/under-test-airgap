package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// The component needs airgap's stand-ins and H2 for airgap's driver, H2 alone for H2, and RestAssured for its tests.
class TestDependenciesTest {

    private static final Pattern COORDINATES = Pattern.compile("[\\w.-]+:[\\w.-]+:\\d[\\w.-]*");

    private static final List<String[]> AIRGAPS_DRIVER = Collections.singletonList(
            new String[] {"jdbc:airgap:postgresql:orders", null});
    private static final List<String[]> H2_ITSELF = Arrays.asList(
            new String[] {"sa"}, new String[] {"jdbc:h2:mem:orders;MODE=PostgreSQL"});

    private static final List<String> TESTS = List.of("java/org/example/behaviours/orders/PlaceAnOrderTest.java");

    @Test
    void namesWhatTheSettingsAndTheTestsNeedWithAVersionEach() {
        assertAll(
                () -> assertThat(TestDependencies.neededBy(AIRGAPS_DRIVER, TESTS, false)).hasSize(4)
                        .allMatch(each -> COORDINATES.matcher(each).matches())
                        .anyMatch(each -> each.startsWith("io.github.fiftieshousewife.airgap:airgap-stand-ins:"))
                        .anyMatch(each -> each.startsWith("com.h2database:h2:"))
                        .anyMatch(each -> each.startsWith("io.rest-assured:rest-assured:"))
                        .anyMatch(each -> each.startsWith("io.rest-assured:json-path:")),
                () -> assertThat(TestDependencies.neededBy(H2_ITSELF, List.of(), true)).hasSize(2)
                        .anyMatch(each -> each.startsWith("com.h2database:h2:"))
                        .anyMatch(each -> each.startsWith("org.liquibase:liquibase-core:4.")),
                () -> assertThat(TestDependencies.neededBy(Collections.<String[]>emptyList(), List.of(), false))
                        .isEmpty());
    }

    // A login by a mailed code reads the code from the stand-ins' mail stand-in, though no setting names it, as an
    // application that reads its mail server's address from its database has none
    @Test
    void addsTheStandInsForTestsThatLogInByAMailedCode() throws IOException {
        final List<String> tests = List.of("java/org/example/behaviours/MailedLogin.java");
        assertThat(TestDependencies.neededBy(H2_ITSELF, tests, false))
                .anyMatch(each -> each.startsWith("io.github.fiftieshousewife.airgap:airgap-stand-ins:"));
    }
}
