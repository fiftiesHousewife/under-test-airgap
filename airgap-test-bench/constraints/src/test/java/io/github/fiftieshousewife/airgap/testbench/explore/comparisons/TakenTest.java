package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// What one comparison shows its field takes: the items it was looked for among before the values compared, the value
// sent among them where it was found there, each place of an array up to 50, no null and no other value sent
class TakenTest {

    @Test
    void takesTheItemsLookedAmongOverTheValuesCompared() {
        assertThat(Taken.of(new Comparison("contains", null, Arrays.asList("AB12", "x"), Arrays.asList("LOAN", "AB12"),
                Outcome.NONE),
                "AB12")).containsExactly("LOAN", "AB12");
    }

    @Test
    void takesNotTheValueSentWhereTheItemsLookedAmongLackIt() {
        assertThat(Taken.of(new Comparison("contains", null, Arrays.asList("AB12", "x"), Arrays.asList("LOAN", "x"),
                Outcome.NONE),
                "AB12")).containsExactly("LOAN", "x");
    }

    @Test
    void takesEachPlaceOfAnArrayUpToFifty() {
        assertThat(Taken.of(new Comparison("index", null, Arrays.asList("7", "400"), Collections.emptyList(),
                Outcome.NONE), "7"))
                .hasSize(49).startsWith("0", "1").doesNotContain("7", "50");
    }

    @Test
    void takesNoNullAndNotTheValueSent() {
        assertThat(Taken.of(new Comparison("equals", null, Arrays.asList(null, "sent", "other"),
                Collections.emptyList(), Outcome.NONE), "sent")).containsExactly("other");
    }

    @Test
    void takesNothingFromAnArrayReadWithNoLength() {
        assertThat(Taken.of(new Comparison("index", null, Collections.singletonList("3"), Collections.emptyList(),
                Outcome.NONE),
                "3")).isEmpty();
    }
}
