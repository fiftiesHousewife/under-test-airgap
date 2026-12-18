package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.JoinRead;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RowsToReachTest {

    @Test
    @DisplayName("A field the code looks a row up by, sent no row's value and not read by the try, asks for a row")
    void looksUpEachReferredFieldTheTryDidntReach() {
        final TryOutcome read = TryOutcome.builder().lookup(Lookup.builder().table("m_group").column("id")
                .value("3458087").build()).build();

        assertThat(ReferencedRows.referenced(model(), read, ReferencedRows.notFromRows(body(), sources())).stream()
                .map(lookup -> String.format(Locale.ROOT, "%s.%s %s %s", lookup.getTable(), lookup.getColumn(),
                        lookup.getValue(), lookup.isFound()))
                .collect(Collectors.toList()))
                .containsExactly("m_product_loan.id 7586039 false");
    }

    @Test
    @DisplayName("A try that failed gets a row for each field the code looks up; one ended in a server error, none")
    void addsTheLookupsToAFailedTryButNotToAServerError() {
        final CreateTries tries = tries(fields(field("productId", "integer", "7586039")));
        final TriedRules rules = new TriedRules(new CreateRequestRules(), "POST /loans",
                (ignored, ignoredPaths) -> List.of(references("productId", "m_product_loan.id")));
        final String sent = tries.body().get("productId");

        assertAll(
                () -> assertThat(rules.added(failed(400), Map.of(), tries).getLookups())
                        .extracting(Lookup::getTable, Lookup::getValue)
                        .containsExactly(tuple("m_product_loan", sent)),
                () -> assertThat(rules.added(failed(500), Map.of(), tries).getLookups()).isEmpty());
    }

    @Test
    @DisplayName("A value two fields sent asks for no row, since the lookup is tied to its field by its value")
    void passesOverAValueTwoFieldsSent() {
        final Map<String, String> sent = Map.of("productId", "4", "officeId", "4");
        assertThat(ReferencedRows.referenced(model(), TryOutcome.builder().build(), sent)).isEmpty();
    }

    @Test
    @DisplayName("Two ids a join table didn't relate when read by one ask for its row holding both, unless one was"
            + " sent twice, the try ended in a server error, or the rows read didn't show the other's column")
    void asksForTheJoinTablesRowRelatingTwoIdsSent() {
        assertAll(
                () -> assertThat(RelatedRows.of(model(), joinRead(403), body())).singleElement()
                        .satisfies(lookup -> assertThat(String.format(Locale.ROOT, "%s.%s %s %s", lookup.getTable(),
                                lookup.getColumn(), lookup.getValue(), lookup.getConditions().getOwn()))
                                .isEqualTo("m_group_client.group_id 3458087 {client_id=1}")),
                () -> assertThat(RelatedRows.of(model(), joinRead(500), body())).isEmpty(),
                () -> assertThat(RelatedRows.of(model(), TryOutcome.builder().joinRead(members("1")).build(),
                        body())).isEmpty(),
                () -> assertThat(RelatedRows.of(model(), TryOutcome.builder().joinRead(members(Map.of())).build(),
                        body())).isEmpty());
    }

    @Test
    @DisplayName("A try that failed gets the row relating two ids a join table read didn't")
    void addsTheRelatingRowToAFailedTry() {
        final CreateTries tries = tries(fields(field("clientId", "integer", "1"), field("groupId", "integer", "3")));
        final TriedRules rules = new TriedRules(new CreateRequestRules(), "POST /loans", (ignored,
                ignoredPaths) -> List.of(
                references("clientId", "m_client.id"), references("groupId", "m_group.id")));
        final TryOutcome read = TryOutcome.builder().status(403).text("{}").joinRead(JoinRead.builder()
                .table("m_group_client").column("group_id").refersTo("m_group.id").value(tries.body().get("groupId"))
                .others(Map.of("client_id", "m_client.id")).held(Map.of("client_id", Set.of())).build()).build();

        assertThat(rules.added(read, Map.of(), tries).getLookups()).extracting(Lookup::getTable)
                .endsWith("m_group_client");
    }

    private static TryOutcome joinRead(final int status) {
        return TryOutcome.builder().status(status).joinRead(members()).build();
    }

    private static JoinRead members(final String... read) {
        return members(Map.of("client_id", Set.of(read)));
    }

    private static JoinRead members(final Map<String, Set<String>> held) {
        return JoinRead.builder().table("m_group_client").column("group_id").refersTo("m_group.id").value("3458087")
                .others(Map.of("client_id", "m_client.id")).held(held).build();
    }

    private static TryOutcome failed(final int status) {
        return TryOutcome.builder().status(status).text("{}").build();
    }

    private static CreateRequestRules model() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(Arrays.asList(references("productId", "m_product_loan.id"), references("clientId", "m_client.id"),
                references("groupId", "m_group.id"), Rule.builder().fieldPath("fundId").keyword("references")
                        .value("m_fund.id").source(RuleSource.SQL).readAt("POST /loans").build()));
        return model;
    }

    private static Map<String, String> body() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("productId", "7586039");
        body.put("clientId", "1");
        body.put("groupId", "3458087");
        body.put("fundId", "4");
        return body;
    }

    private static Map<String, String> sources() {
        final Map<String, String> sources = new LinkedHashMap<>();
        body().keySet().forEach(path -> sources.put(path, "example"));
        sources.put("clientId", "row");
        return sources;
    }

    private static Rule references(final String path, final String column) {
        return Rule.builder().fieldPath(path).keyword("references").value(column).source(RuleSource.BYTECODE)
                .readAt("LoanAssembler.assemble").build();
    }
}
