package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordLines;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StatementShapesTest {

    private static final String MARKER = "1000003";

    @Test
    @DisplayName("A try whose only INSERT records the command, binding the body as text beside common values, made no"
            + " row of its own")
    void readsNoTableWhereTheOnlyValuesSentThatAnInsertBoundAreCommonOnes() throws IOException {
        assertThat(new TryReading(Collections.emptyList()).of(TryReadingTest.sent(200, "command-only.jsonl"),
                Arrays.asList("1", "false", "Client_FirstName")).getMadeIn()).isNull();
    }

    @Test
    @DisplayName("A literal written in a lookup's statement, as an active client's status, is among its conditions")
    void holdsALiteralWrittenInTheLookupAmongItsConditions() {
        final List<Lookup> lookups = new TryReading(Collections.emptyList()).of(TrySent.builder().status(404)
                .text("").lines(RecordLines.activeClientLookup(MARKER)).build(), Collections.singleton(MARKER))
                .getLookups();

        assertThat(lookups).singleElement().satisfies(lookup -> assertThat(lookup.getConditions().getOwn())
                .containsEntry("status", "ACTIVE"));
    }

    @Test
    @DisplayName("A read of a join table by one key keeps its other keys and the ids its rows held in each, if every"
            + " row showed one; another table's, none")
    void readsEachReadOfAJoinTableByOneOfItsKeys() throws IOException {
        assertThat(new TryReading(members()).of(TryReadingTest.sent(403, "group-members.jsonl"),
                Collections.emptyList()).getJoinReads().stream()
                .map(join -> String.format(Locale.ROOT, "%s.%s -> %s %s %s %s", join.getTable(), join.getColumn(),
                        join.getRefersTo(), join.getValue(), join.getOthers(), join.getHeld()))
                .collect(Collectors.toList()))
                .containsExactly("m_group_client.group_id -> m_group.id 10 {client_id=m_client.id} {client_id=[]}",
                        "m_group_client.group_id -> m_group.id 11 {client_id=m_client.id} {client_id=[7]}",
                        "m_group_client.group_id -> m_group.id 12 {client_id=m_client.id} {}");
    }

    private static List<Table> members() {
        return Arrays.asList(new Table("m_group", columns("id"), Collections.emptyList()),
                new Table("m_client", columns("id", "display_name"), Collections.emptyList()),
                new Table("m_group_client", columns("group_id", "client_id"),
                        Arrays.asList(key("m_group_client", "group_id", "m_group"),
                                key("m_group_client", "client_id", "m_client"))),
                new Table("m_loan", columns("id", "principal", "client_id", "group_id"),
                        Arrays.asList(key("m_loan", "client_id", "m_client"), key("m_loan", "group_id", "m_group"))));
    }

    private static List<Column> columns(final String... names) {
        return Arrays.stream(names).map(name -> Column.builder().name(name).type("BIGINT").build())
                .collect(Collectors.toList());
    }

    private static ForeignKey key(final String table, final String column, final String refersTo) {
        return ForeignKey.builder().table(table).column(column).refersTo(refersTo).referredColumn("id").build();
    }
}
