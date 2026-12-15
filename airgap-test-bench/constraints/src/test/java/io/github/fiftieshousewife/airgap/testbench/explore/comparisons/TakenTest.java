package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// What one comparison shows its field takes: the items it was looked for among before the values compared, each place
// of an array up to 50, no null and no value the field was sent
class TakenTest {

    @Test
    void takesTheItemsLookedAmongOverTheValuesCompared() {
        assertThat(Taken.of(new Comparison("contains", null, Arrays.asList("AB12", "x"), Arrays.asList("LOAN", "AB12")),
                "AB12")).containsExactly("LOAN");
    }

    @Test
    void takesEachPlaceOfAnArrayUpToFifty() {
        assertThat(Taken.of(new Comparison("index", null, Arrays.asList("7", "400"), Collections.emptyList()), "7"))
                .hasSize(49).startsWith("0", "1").doesNotContain("7", "50");
    }

    @Test
    void takesNoNullAndNotTheValueSent() {
        assertThat(Taken.of(new Comparison("equals", null, Arrays.asList(null, "sent", "other"),
                Collections.emptyList()), "sent")).containsExactly("other");
    }

    @Test
    void takesNothingFromAnArrayReadWithNoLength() {
        assertThat(Taken.of(new Comparison("index", null, Collections.singletonList("3"), Collections.emptyList()),
                "3")).isEmpty();
    }
}
