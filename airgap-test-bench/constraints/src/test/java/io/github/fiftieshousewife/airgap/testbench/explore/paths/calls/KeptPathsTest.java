package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KeptPathsTest {

    @Test
    @DisplayName("Every way to a site with different conditions is kept, and a way with the same conditions once")
    void keepsEachWayToASiteOnce() {
        final List<PathTo> ways = ways(70);
        ways.add(1, ways.get(0));
        assertThat(kept(ways, ignored -> { })).hasSize(70);
    }

    @Test
    @DisplayName("A method with more than 40,000 ways keeps the first 40,000 and reports the limit")
    void keepsFortyThousandWaysAndReportsTheRest() {
        final List<String> reached = new ArrayList<>();
        final List<PathTo> ways = IntStream.range(0, KeptPaths.MOST_WAYS + 1)
                .mapToObj(each -> new PathTo(Collections.emptyList(), Site.builder()
                        .where(String.format(Locale.ROOT, "Loans.create:%d", each))
                        .failure(new Constant("x"))
                        .build()))
                .collect(Collectors.toList());
        final List<PathTo> kept = kept(ways, reached::add);
        assertAll(
                () -> assertThat(kept).hasSize(KeptPaths.MOST_WAYS),
                () -> assertThat(reached).containsExactly("Loans.create: 40000 ways kept, the rest not read"));
    }

    @Test
    @DisplayName("A way wider than another to the same site, or with conditions that cannot all hold, is dropped")
    void dropsWiderAndImpossibleWays() {
        final Condition one = new Condition("==", new Parameter(1), new Constant(1));
        final Condition two = new Condition("==", new Parameter(2), new Constant(2));
        final Site site = ways(1).get(0).getSite();
        final List<PathTo> kept = kept(Arrays.asList(
                new PathTo(Arrays.asList(one, two), site),
                new PathTo(Collections.singletonList(one), site),
                new PathTo(Arrays.asList(two, new Condition("==", new Parameter(2), new Constant(3))), site),
                new PathTo(Arrays.asList(two, new Condition("!=", new Parameter(2), new Constant(2))), site)),
                ignored -> { });
        assertThat(kept).extracting(PathTo::getConditions).containsExactly(Collections.singletonList(one));
    }

    @Test
    @DisplayName("A narrower way to a site added later removes the wider ways kept")
    void narrowerWayRemovesWiderOnes() {
        final Condition one = new Condition("==", new Parameter(1), new Constant(1));
        final Site site = ways(1).get(0).getSite();
        final List<PathTo> kept = kept(Arrays.asList(
                new PathTo(Arrays.asList(one, new Condition("==", new Parameter(2), new Constant(2))), site),
                new PathTo(Arrays.asList(one, new Condition("==", new Parameter(3), new Constant(3))), site),
                new PathTo(Collections.singletonList(one), site)),
                ignored -> { });
        assertThat(kept).extracting(PathTo::getConditions).containsExactly(Collections.singletonList(one));
    }

    private static List<PathTo> kept(final List<PathTo> ways, final Consumer<String> reached) {
        final KeptPaths kept = new KeptPaths(new Shared(), reached, "Loans.create");
        kept.addAll(ways);
        return kept.paths();
    }

    private static List<PathTo> ways(final int count) {
        final Site site = Site.builder()
                .where("Loans.create:12")
                .failure(new Constant("x"))
                .arguments(Collections.emptyList())
                .build();
        return IntStream.range(0, count)
                .mapToObj(each -> new PathTo(
                        Collections.singletonList(new Condition("==", new Parameter(1), new Constant(each))), site))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
