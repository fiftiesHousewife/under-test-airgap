package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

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

    @Test
    void namesWhatTheSettingsAndTheTestsNeedWithAVersionEach() {
        assertAll(
                () -> assertThat(TestDependencies.neededBy(AIRGAPS_DRIVER, true, false)).hasSize(5)
                        .allMatch(each -> COORDINATES.matcher(each).matches())
                        .anyMatch(each -> each.startsWith("io.github.fiftieshousewife.airgap:airgap-stand-ins:"))
                        .anyMatch(each -> each.startsWith("com.h2database:h2:"))
                        .anyMatch(each -> each.startsWith("io.rest-assured:rest-assured:"))
                        .anyMatch(each -> each.startsWith("io.rest-assured:json-path:"))
                        .anyMatch(each -> each.startsWith("org.assertj:assertj-core:")),
                () -> assertThat(TestDependencies.neededBy(H2_ITSELF, false, true)).hasSize(2)
                        .anyMatch(each -> each.startsWith("com.h2database:h2:"))
                        .anyMatch(each -> each.startsWith("org.liquibase:liquibase-core:4.")),
                () -> assertThat(TestDependencies.neededBy(Collections.<String[]>emptyList(), false, false)).isEmpty());
    }
}
