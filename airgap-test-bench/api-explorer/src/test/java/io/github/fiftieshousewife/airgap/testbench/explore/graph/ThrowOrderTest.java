package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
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

    @Test
    @DisplayName("Stacks cut where a framework's frames repeat line up by the frames they share")
    void linesUpStacksCutInRepeatedFrames() {
        final List<String> framework = Arrays.asList("a.R.create:12", "f.P.proceed:9", "f.I.invoke:4", "f.P.proceed:9",
                "f.I.invoke:4", "f.P.proceed:9");
        final List<String> earlier = new ArrayList<>(Arrays.asList("a.M.accounts:9", "a.V.one:20", "a.V.create:30"));
        earlier.addAll(framework.subList(0, 4));
        final List<String> later = new ArrayList<>(Arrays.asList("a.V.two:40", "a.V.create:31"));
        later.addAll(framework.subList(0, 5));
        assertThat(ThrowOrder.compare(later, earlier)).isPositive();
    }
}
