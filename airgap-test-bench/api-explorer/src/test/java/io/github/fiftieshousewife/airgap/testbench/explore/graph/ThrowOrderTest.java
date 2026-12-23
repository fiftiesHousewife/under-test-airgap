package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ThrowOrderTest {

    private static final List<String> AT_LENGTH = Arrays.asList("a.V.length:40", "a.V.create:20", "a.R.post:5");
    private static final List<String> AT_ACCOUNTS = Arrays.asList("a.M.accounts:9", "a.V.create:30", "a.R.post:5");
    private static final List<String> AT_PARSE = Arrays.asList("a.J.parse:3", "a.V.create:12", "a.R.post:5");
    private static final List<String> CUT_DEEPER = Arrays.asList("a.M.deep:2", "a.M.accounts:9", "a.V.create:30");

    @Test
    @DisplayName("A throw is later where it went on from a later line of the method two stacks part in, cut or not")
    void ordersByTheLineInTheDeepestSharedMethod() {
        assertAll(
                () -> assertThat(ThrowOrder.compare(AT_ACCOUNTS, AT_LENGTH)).isPositive(),
                () -> assertThat(ThrowOrder.compare(AT_PARSE, AT_LENGTH)).isNegative(),
                () -> assertThat(ThrowOrder.compare(CUT_DEEPER, AT_LENGTH)).isPositive(),
                () -> assertThat(ThrowOrder.compare(AT_LENGTH, Arrays.asList("a.W.other:1", "a.R.post:5"))).isZero());
    }
}
