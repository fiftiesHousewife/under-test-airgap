package io.github.fiftieshousewife.airgap.testbench.explore.tables;


import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class TableLevelsTest {

    private static ForeignKey key(final String from, final String to, final boolean nullable) {
        return ForeignKey.builder().table(from).column(to + "_id").refersTo(to).nullable(nullable).build();
    }

    @Test
    void placesATableWithNoKeysAtLevelZeroAndEachTableOneAboveTheHighestItRefersTo() {
        final TableLevels levels = TableLevels.of(Arrays.asList("loan", "client", "office", "fund"),
                Arrays.asList(key("loan", "client", false), key("client", "office", false), key("loan", "fund", true)));

        assertAll(
                () -> assertThat(levels.levelOf("office")).isZero(),
                () -> assertThat(levels.levelOf("fund")).isZero(),
                () -> assertThat(levels.levelOf("client")).isEqualTo(1),
                () -> assertThat(levels.levelOf("loan")).isEqualTo(2),
                () -> assertThat(levels.count()).isEqualTo(3),
                () -> assertThat(levels.broken()).isEmpty());
    }

    @Test
    void leavesOutAKeyToItsOwnTable() {
        final TableLevels levels = TableLevels.of(Collections.singletonList("staff"),
                Collections.singletonList(key("staff", "staff", true)));

        assertAll(
                () -> assertThat(levels.levelOf("staff")).isZero(),
                () -> assertThat(levels.broken()).isEmpty());
    }

    @Test
    void breaksACycleAtItsNullableKey() {
        final ForeignKey nullable = key("group", "loan", true);
        final TableLevels levels = TableLevels.of(Arrays.asList("loan", "group"),
                Arrays.asList(key("loan", "group", false), nullable));

        assertAll(
                () -> assertThat(levels.levelOf("group")).isZero(),
                () -> assertThat(levels.levelOf("loan")).isEqualTo(1),
                () -> assertThat(levels.broken()).containsExactly(nullable));
    }

    @Test
    void breaksACycleOnlyAtAKeyInsideIt() {
        final List<ForeignKey> keys = Arrays.asList(key("charge", "loan", true), key("loan", "group", false),
                key("group", "loan", false));
        final TableLevels levels = TableLevels.of(Arrays.asList("charge", "loan", "group"), keys);

        assertAll(
                () -> assertThat(levels.broken()).doesNotContain(keys.get(0)).hasSize(1),
                () -> assertThat(levels.levelOf("charge")).isEqualTo(2));
    }
}
