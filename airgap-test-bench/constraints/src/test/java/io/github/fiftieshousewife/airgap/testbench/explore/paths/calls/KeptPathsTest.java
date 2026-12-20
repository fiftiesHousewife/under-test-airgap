package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KeptPathsTest {

    @Test
    @DisplayName("A site with more than 16 ways keeps the first 16 and reports the limit")
    void keepsSixteenWaysToASiteAndReportsTheRest() {
        final Site site = Site.builder()
                .where("Loans.create:12")
                .failure(new Constant("x"))
                .arguments(Collections.emptyList())
                .build();
        final List<PathTo> ways = IntStream.range(0, 20)
                .mapToObj(each -> new PathTo(
                        Collections.singletonList(new Condition("==", new Parameter(1), new Constant(each))), site))
                .collect(Collectors.toList());
        final List<String> reached = new ArrayList<>();
        final List<PathTo> kept = KeptPaths.of(ways, reached::add);
        assertAll(
                () -> assertThat(kept).hasSize(16),
                () -> assertThat(reached).containsExactly("Loans.create:12: 20 ways, the first 16 kept"));
    }
}
