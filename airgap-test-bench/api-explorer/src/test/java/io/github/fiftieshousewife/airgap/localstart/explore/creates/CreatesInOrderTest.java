package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.ScriptedCreate.needing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// The order a lending application's creates run in, each scripted to reach its table and ask for rows or end as the
// real ones did, and asking again when it runs again, as a real one sends its last body again
class CreatesInOrderTest {

    private static final List<String> LEVELS = Arrays.asList("m_office", "m_client", "m_loan");

    private final List<String> madeWithSql = new ArrayList<>();
    private final List<String> runs = new ArrayList<>();

    private CreateRun create(final String name, final String table, final Next... script) {
        return new ScriptedCreate(name, table, script).recordingIn(runs);
    }

    private Map<String, Next> run(final Optional<String> failure, final CreateRun... creates) {
        return new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.getTable());
            return failure.map(text -> GivenRow.ended(Next.stopped(text)))
                    .orElseGet(() -> GivenRow.made(String.valueOf(40 + madeWithSql.size())));
        }, table -> LEVELS.contains(table) ? LEVELS.indexOf(table) : Integer.MAX_VALUE).run(Arrays.asList(creates));
    }

    @Test
    void surveysEachCreateUpToItsFirstLookupThatNeedsARowAndKeepsOneThatMadeARow() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", "m_client", Next.made("m_client")),
                create("POST /loans", "m_loan", needing("m_fund"), Next.made("m_loan")));

        assertAll(
                () -> assertThat(runs).containsExactly("POST /clients", "POST /loans", "POST /loans"),
                () -> assertThat(ends.values()).extracting(Next::getStep).containsOnly(Next.Step.SUCCEEDED));
    }

    @Test
    void runsTheCreatesAfterTheSurveyInTheOrderOfTheirTablesLevels() {
        run(Optional.empty(),
                create("POST /loans", "m_loan", needing("m_fund"), Next.made("m_loan")),
                create("POST /reports", "", needing("m_fund"), Next.made("m_report")),
                create("POST /clients", "m_client", needing("m_fund"), Next.made("m_client")),
                create("POST /offices", "m_office", needing("m_fund"), Next.made("m_office")));

        assertThat(runs.subList(4, 8)).as("reports, of no known table, run in the offices' lookup of m_fund")
                .containsExactly("POST /offices", "POST /reports", "POST /clients", "POST /loans");
    }

    // The offices' create runs first, as its table is lowest; inside it, its lookup runs the clients' create, and
    // the loans' create only after
    @Test
    void runsOnlyTheCreateOfTheTableALookupNeeds() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /loans", "m_loan", needing("m_fund"), Next.made("m_loan")),
                create("POST /offices", "m_office", needing("m_client"), Next.made("m_office")),
                create("POST /clients", "m_client", needing("m_fund", "2"), Next.made("m_client")));

        assertAll(
                () -> assertThat(runs.subList(3, 6)).containsExactly("POST /offices", "POST /clients", "POST /loans"),
                () -> assertThat(ends.values()).extracting(Next::getStep).containsOnly(Next.Step.SUCCEEDED));
    }

    @Test
    void makesARowWithSqlWhenNoCreateMakesTheTable() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", "m_client", needing("m_office"), Next.made("m_client")),
                create("POST /loans", "m_loan", Next.made("m_loan")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(runs).containsExactly("POST /clients", "POST /loans", "POST /clients"),
                () -> assertThat(ends.get("POST /clients").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    @Test
    void endsACreateAsBlockedByTheCreateOfItsTableThatMadeNoRow() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", "m_client", Next.stopped("The parameter `officeId` is mandatory.")),
                create("POST /loans", "m_loan", needing("m_client"), Next.made("m_loan")));

        assertAll(
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.NOT_SENT),
                () -> assertThat(ends.get("POST /loans").getText()).isEqualTo("POST /clients"),
                () -> assertThat(madeWithSql).isEmpty());
    }

    @Test
    void runsTheCreateOnceMoreWhenTheRowsItMadeDoNotMeetTheLookup() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", "m_client", Next.made("m_client")),
                create("POST /loans", "m_loan", needing("m_client"), Next.made("m_loan")));

        assertAll(
                () -> assertThat(madeWithSql).isEmpty(),
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    @Test
    void endsACreateWhoseRowMadeWithSqlDoesNotMeetItsLookup() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /clients", "m_client", needing("m_office"), needing("m_office", "41")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.get("POST /clients").getText()).contains("m_office"));
    }

    // A charge's account by its marker, then a product's by an example its fields share: the same conditions, but
    // the row made for the first doesn't meet the second
    @Test
    void makesAnotherRowForTheSameConditionsByAnotherValue() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /charges", "m_charge", needing("m_office", "2562907"), Next.made("m_charge")),
                create("POST /products", "m_product", needing("m_office", "1"), Next.made("m_product")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office", "m_office"),
                () -> assertThat(ends.get("POST /products").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    // A row of a table whose create is running, as two tables refer to each other, is made with SQL
    @Test
    void makesARowWithSqlForATableWhoseCreateIsRunning() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /offices", "m_office", needing("m_client"), Next.made("m_office")),
                create("POST /clients", "m_client", needing("m_office"), Next.made("m_client")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.values()).extracting(Next::getStep).containsOnly(Next.Step.SUCCEEDED));
    }

    @Test
    void endsACreateWhoseRowCouldNotBeMade() {
        final Map<String, Next> ends = run(Optional.of("NULL not allowed for column opening_date"),
                create("POST /clients", "m_client", needing("m_office")));

        assertThat(ends.get("POST /clients").getText()).isEqualTo("NULL not allowed for column opening_date");
    }
}
