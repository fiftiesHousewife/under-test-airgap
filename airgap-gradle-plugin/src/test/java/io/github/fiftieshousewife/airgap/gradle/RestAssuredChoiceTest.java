package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// RestAssured's JsonPath, which the generated tests read the explorer's behaviours with, comes at RestAssured's own
// version, so the two always agree.
class RestAssuredChoiceTest {

    @Test
    void addsRestAssuredsJsonPathAtRestAssuredsOwnVersion() {
        assertThat(RestAssuredChoice.withJsonPath("io.rest-assured:rest-assured:7.0.0"))
                .containsExactly("io.rest-assured:rest-assured:7.0.0", "io.rest-assured:json-path:7.0.0");
    }
}
