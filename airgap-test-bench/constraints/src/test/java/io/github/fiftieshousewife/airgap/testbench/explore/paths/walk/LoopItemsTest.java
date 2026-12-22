package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Flags;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Orders;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoopItemsTest {

    private static Stream<List<Condition>> waysToTheMatch(final String name) {
        return waysToTheMatch(WalkFixtures.paths(Flags.class, name, "(Ljava/lang/String;)V"), "flag.not.boolean");
    }

    private static Stream<List<Condition>> waysToTheMatch(final List<PathTo> paths, final String site) {
        return paths.stream()
                .filter(p -> String.valueOf(p.getSite()).contains(site))
                .flatMap(p -> p.getConditions().stream())
                .filter(c -> c.getLeft() instanceof Merge)
                .flatMap(c -> ((Merge) c.getLeft()).getWhen().get(1).stream());
    }

    @Test
    @DisplayName("A value set in a loop on a match is reached on the first pass, a continue jumping to a goto back")
    void aValueSetInALoopIsReachedOnTheFirstPass() {
        assertThat(waysToTheMatch("create").map(String::valueOf))
                .contains("[Arrays.asList(\"true,false\".split(\",\")).iterator().hasNext() != 0,"
                        + " eachItem(Arrays.asList(\"true,false\".split(\",\"))).equals(either[body[flag],"
                        + " null]) != 0]");
    }

    @Test
    @DisplayName("A value made text by toString is matched as that text, not as the value it was made from")
    void keepsTheTextAValueIsMadeInto() {
        assertThat(waysToTheMatch("typed").map(String::valueOf))
                .anySatisfy(way -> assertThat(way).contains("null].toString()) != 0"));
    }

    private static Stream<Term> itemsOnTheWayTo(final String name, final String site) {
        return WalkFixtures.paths(Orders.class, name, "(Ljava/util/List;)V")
                .stream()
                .filter(p -> String.valueOf(p.getSite()).contains(site))
                .flatMap(p -> p.getConditions().stream())
                .flatMap(c -> Stream.of(c.getLeft(), c.getRight()))
                .flatMap(Terms::within)
                .filter(Each::isItem);
    }

    @Test
    @DisplayName("Two loops over one list, one in the other, each hold an item of their own")
    void twoLoopsOverOneListHoldTwoItems() {
        assertThat(itemsOnTheWayTo("unique", "code.duplicate").distinct()).hasSize(2);
    }

    @Test
    @DisplayName("An iterator made in a loop gives its first item each time round, not each item")
    void anIteratorMadeInALoopGivesItsFirstItem() {
        assertThat(itemsOnTheWayTo("firstLines", "first.line.empty").distinct()).hasSize(1);
    }

    @Test
    @DisplayName("A value set for a later item is undecided where an earlier item may have left the loop by a throw")
    void aLaterItemIsUndecidedWhereAnEarlierOneMayHaveThrown() {
        assertThat(waysToTheMatch(WalkFixtures.paths(Orders.class, "named", "(Ljava/util/List;)V"), "code.missing")
                        .map(String::valueOf))
                .isNotEmpty()
                .allSatisfy(way -> assertThat(way).contains("an earlier item may have left the loop"));
    }
}
