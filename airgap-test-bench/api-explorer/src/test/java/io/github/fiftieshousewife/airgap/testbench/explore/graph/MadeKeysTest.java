package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.record.Got;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import io.github.fiftieshousewife.airgap.testbench.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader.Recorded;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MadeKeysTest {

    private static final String CLIENT = "insert into m_client (name) values (?)";
    private static final String NOTE = "insert into m_note (text) values (?)";

    @Test
    @DisplayName("A row's key is the key its INSERT generated, by the INSERT's table, the first of each table's")
    void keysEachTableByItsInsertsGeneratedKey() {
        final List<Recorded> recorded = Arrays.asList(ran(CLIENT, "main", null), keys(CLIENT, "main", "7"),
                ran(NOTE, "main", null), keys(NOTE, "main", "9"), ran(CLIENT, "main", null), keys(CLIENT, "main", "8"));
        assertThat(MadeKeys.of(recorded)).containsExactly(entry("m_client", "7"), entry("m_note", "9"));
    }

    @Test
    @DisplayName("A key generated on another thread, or for an INSERT that changed no row, is no row's key")
    void leavesOutKeysOfNoRowMade() {
        final List<Recorded> recorded = Arrays.asList(ran(CLIENT, "main", 0), keys(CLIENT, "main", "7"),
                ran(NOTE, "main", null), keys(NOTE, "other", "9"));
        assertThat(MadeKeys.of(recorded)).isEmpty();
    }

    @Test
    @DisplayName("A table's key is left out where more than one thread inserted into it")
    void leavesOutATableTwoThreadsInsertedInto() {
        final List<Recorded> recorded = Arrays.asList(ran(CLIENT, "main", null), keys(CLIENT, "main", "7"),
                ran(CLIENT, "other", null), keys(CLIENT, "other", "8"));
        assertThat(MadeKeys.of(recorded)).isEmpty();
    }

    @Test
    @DisplayName("An INSERT into a table its schema qualifies keys the table by its own name")
    void keysATableItsSchemaQualifies() {
        final String qualified = "insert into lending.m_client (name) values (?)";
        assertThat(MadeKeys.of(Arrays.asList(ran(qualified, "main", null), keys(qualified, "main", "7"))))
                .containsExactly(entry("m_client", "7"));
    }

    private static Map.Entry<String, String> entry(final String table, final String key) {
        return new AbstractMap.SimpleImmutableEntry<>(table, key);
    }

    private static Ran ran(final String sql, final String thread, final Integer updated) {
        return Ran.builder().sql(sql).thread(thread).caller("").bound(Collections.emptyList()).updated(updated)
                .build();
    }

    private static Got keys(final String sql, final String thread, final String key) {
        return Got.builder().sql(sql).thread(thread).caller("").made(Got.GENERATED_KEYS).rows(1).whole(true)
                .values(Collections.singletonList(new ReadValue("m_client.id", key))).build();
    }
}
