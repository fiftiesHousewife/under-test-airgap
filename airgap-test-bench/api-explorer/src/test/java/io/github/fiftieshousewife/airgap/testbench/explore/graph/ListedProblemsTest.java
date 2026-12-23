package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ListedProblemsTest {

    @Test
    @DisplayName("A response lists as many problems as its list nearest the top holds, and none if it isn't JSON")
    void countsTheLongestList() {
        assertAll(
                () -> assertThat(ListedProblems.in("{\"errors\":[{\"f\":\"a\",\"args\":[1,2,3]},{\"f\":\"b\"}]}"))
                        .isEqualTo(2),
                () -> assertThat(ListedProblems.in("Bad Request")).isZero());
    }
}
