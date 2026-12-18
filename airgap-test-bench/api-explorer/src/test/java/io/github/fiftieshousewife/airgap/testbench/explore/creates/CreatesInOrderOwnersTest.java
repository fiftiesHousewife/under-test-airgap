package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.ScriptedCreate.needing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// A create that looks up a row before its INSERT runs, as an office's create looks up its parent office, isn't known
// to make its table after the survey: another create's lookup of that table runs it before a row is made with SQL
class CreatesInOrderOwnersTest {

    private final List<String> madeWithSql = new ArrayList<>();

    @Test
    void runsAWaitingCreateWhoseTableIsUnknownBeforeMakingARowWithSql() {
        final Map<String, Next> ends = new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.getTable());
            return GivenRow.made("41");
        }, ignored -> 0).run(Arrays.asList(
                new ScriptedCreate("POST /clients", "m_client", needing("m_office"), Next.made("m_client")),
                new ScriptedCreate("POST /offices", "m_office", needing("m_code"), Next.made("m_office"))
                        .knownOnceMade()));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_code"),
                () -> assertThat(ends.get("POST /clients").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    @Test
    @DisplayName("A create that needs a row of a table only a failed create's code saves in waits on that create, and"
            + " no row is made with SQL")
    void waitsOnTheFailedCreateWhoseCodeSavesTheTable() {
        final Map<String, Next> ends = new CreatesInOrder(this::withSql, ignored -> 0).run(Arrays.asList(
                new ScriptedCreate("POST /loans", "m_loan", needing("m_product"), Next.made("m_loan")),
                new ScriptedCreate("POST /products", "", Next.stopped("a rule it broke")).saving("m_product")));

        assertAll(
                () -> assertThat(madeWithSql).isEmpty(),
                () -> assertThat(ends.get("POST /loans")).isEqualTo(Next.blocked("POST /products")));
    }

    @Test
    @DisplayName("A table the code of several failed creates saves in, as a record of each command, is made with SQL")
    void makesARowWithSqlForATableSeveralCreatesCodeSavesIn() {
        new CreatesInOrder(this::withSql, ignored -> 0).run(Arrays.asList(
                new ScriptedCreate("POST /loans", "m_loan", needing("m_command"), Next.made("m_loan")),
                new ScriptedCreate("POST /products", "", Next.stopped("a rule")).saving("m_command"),
                new ScriptedCreate("POST /charges", "", Next.stopped("a rule")).saving("m_command")));

        assertThat(madeWithSql).containsExactly("m_command");
    }

    private GivenRow withSql(final Lookup lookup) {
        madeWithSql.add(lookup.getTable());
        return GivenRow.made("41");
    }

    @Test
    @DisplayName("A create run again for a row, which fails then, keeps the success it had")
    void keepsTheSuccessOfACreateThatFailsWhenRunAgainForARow() {
        final Map<String, Next> ends = new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.getTable());
            return GivenRow.made("41");
        }, table -> "m_staff".equals(table) ? 0 : 1).run(Arrays.asList(new SucceedsOnce("POST /staff", "m_staff"),
                new ScriptedCreate("POST /reassignments", "m_reassignment", needing("m_staff", "99"),
                        Next.made("m_reassignment"))));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_staff"),
                () -> assertThat(ends.get("POST /staff").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    @Test
    @DisplayName("A join table's rows relating two ids are made with SQL at once, one for each pair, not by the create"
            + " that makes its table")
    void makesEachRelatingRowWithSqlAtOnce() {
        final Map<String, Next> ends = new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.madeAs("10"));
            return GivenRow.made("10");
        }, ignored -> 0).run(Arrays.asList(
                new ScriptedCreate("POST /groups", "m_group_client", Next.made("m_group_client")),
                new ScriptedCreate("POST /loans", "m_loan", relating("1"), relating("2"), Next.made("m_loan"))));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("{client_id=1, group_id=10}",
                        "{client_id=2, group_id=10}"),
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    private static Next relating(final String client) {
        return Next.needsRow(Lookup.builder().table("m_group_client").column("group_id").value("10").relating(true)
                .conditions(RowConditions.builder().table("m_group_client").lookedUpBy("group_id")
                        .own(Collections.singletonMap("client_id", client)).build()).build());
    }

    private static final class SucceedsOnce implements CreateRun {

        private final String route;
        private final String table;
        private int runs;

        SucceedsOnce(final String route, final String table) {
            this.route = route;
            this.table = table;
        }

        @Override
        public String name() {
            return route;
        }

        @Override
        public String reached() {
            return table;
        }

        @Override
        public Next run(final RowMaker rows) {
            runs++;
            return runs == 1 ? Next.made(table) : Next.stopped("a unique value it sent is taken");
        }
    }
}
