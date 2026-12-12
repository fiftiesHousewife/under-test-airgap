package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// The order a lending application's creates run in, each scripted to ask for a row or end as the real ones did
class CreateWorkListTest {

    private final List<String> madeWithSql = new ArrayList<>();
    private final List<String> runs = new ArrayList<>();

    private static Next needing(final String table) {
        return needing(table, "1");
    }

    private static Next needing(final String table, final String value) {
        return Next.needsRow(Lookup.builder().table(table).column("id").value(value).referred(true).build());
    }

    // A create that goes through its script once: each lookup it needs handed to the rows, until it ends
    private CreateRun create(final String name, final Next... script) {
        return new CreateRun() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Next run(final RowMaker rows) {
                runs.add(name);
                return scripted(rows, script);
            }
        };
    }

    private static Next scripted(final RowMaker rows, final Next... script) {
        for (final Next next : script) {
            if (next.getStep() != Next.Step.NEEDS_ROW) {
                return next;
            }
            final Optional<String> failure = rows.make(next.getNeeded());
            if (failure.isPresent()) {
                return Next.stopped(failure.get());
            }
        }
        return Next.stopped("the script ended");
    }

    private Map<String, Next> run(final Optional<String> failure, final CreateRun... creates) {
        return new CreateWorkList(lookup -> {
            madeWithSql.add(lookup.getTable());
            return failure;
        }).run(Arrays.asList(creates));
    }

    @Test
    void runsTheCreateOfTheTableALookupNeedsThere() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /loans", needing("m_client"), Next.made("m_loan")),
                create("POST /clients", Next.made("m_client")));

        assertAll(
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.MADE),
                () -> assertThat(runs).containsExactly("POST /loans", "POST /clients"),
                () -> assertThat(madeWithSql).isEmpty());
    }

    @Test
    void makesARowWithSqlWhenNoCreateMakesTheTable() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", needing("m_office"), Next.made("m_client")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.get("POST /clients").getStep()).isEqualTo(Next.Step.MADE));
    }

    @Test
    void makesARowWithSqlWhenTheRowACreateMadeDoesNotMeetTheLookup() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /loans", needing("m_client"), needing("m_client"), Next.made("m_loan")),
                create("POST /clients", Next.made("m_client")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_client"),
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.MADE));
    }

    @Test
    void endsACreateWhoseRowMadeWithSqlDoesNotMeetItsLookup() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", needing("m_office"), needing("m_office"), needing("m_office")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.get("POST /clients").getText()).contains("m_office"));
    }

    // A charge's account by its marker, then a product's by an example its fields share: the same conditions, but
    // the row made for the first doesn't meet the second
    @Test
    void makesAnotherRowForTheSameConditionsByAnotherValue() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /charges", needing("m_office", "2562907"), Next.made("m_charge")),
                create("POST /products", needing("m_office", "1"), Next.made("m_product")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office", "m_office"),
                () -> assertThat(ends.get("POST /products").getStep()).isEqualTo(Next.Step.MADE));
    }

    // Each create runs once: a row of a table whose create is already running is made with SQL
    @Test
    void makesARowWithSqlForATableWhoseCreateIsRunning() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /offices", needing("m_client"), Next.made("m_office")),
                create("POST /clients", needing("m_office"), Next.made("m_client")));

        assertAll(
                () -> assertThat(runs).containsExactly("POST /offices", "POST /clients"),
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.values()).extracting(Next::getStep).containsOnly(Next.Step.MADE));
    }

    @Test
    void endsACreateWhoseRowCouldNotBeMade() {
        final Map<String, Next> ends = run(Optional.of("NULL not allowed for column opening_date"),
                create("POST /clients", needing("m_office")));

        assertThat(ends.get("POST /clients").getText()).isEqualTo("NULL not allowed for column opening_date");
    }
}
