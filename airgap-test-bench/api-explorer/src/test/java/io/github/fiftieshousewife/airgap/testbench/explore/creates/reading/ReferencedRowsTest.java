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
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReferencedRowsTest {

    @Test
    @DisplayName("A field the code looks a row up by, sent no row's value and not read by the try, asks for a row")
    void looksUpEachReferredFieldTheTryDidntReach() {
        final TryOutcome read = TryOutcome.builder().lookup(Lookup.builder().table("m_group").column("id")
                .value("3458087").build()).build();

        assertThat(ReferencedRows.of(model(), read, ReferencedRows.notFromRows(body(), sources())).stream()
                .map(lookup -> String.format("%s.%s %s %s", lookup.getTable(), lookup.getColumn(), lookup.getValue(),
                        lookup.isFound()))
                .collect(Collectors.toList()))
                .containsExactly("m_product_loan.id 7586039 false");
    }

    @Test
    @DisplayName("A try that failed gets a row for each field the code looks up; one ended in a server error, none")
    void addsTheLookupsToAFailedTryButNotToAServerError() {
        final CreateTries tries = tries(fields(field("productId", "integer", "7586039")));
        final TriedRules rules = new TriedRules(new CreateRules(), "POST /loans",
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
        assertThat(ReferencedRows.of(model(), TryOutcome.builder().build(), sent)).isEmpty();
    }

    private static TryOutcome failed(final int status) {
        return TryOutcome.builder().status(status).text("{}").build();
    }

    private static CreateRules model() {
        final CreateRules model = new CreateRules();
        model.add(Arrays.asList(references("productId", "m_product_loan.id"), references("clientId", "m_client.id"),
                references("groupId", "m_group.id"), Rule.builder().path("fundId").keyword("references")
                        .value("m_fund.id").evidence(Evidence.SQL).where("POST /loans").build()));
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
        return Rule.builder().path(path).keyword("references").value(column).evidence(Evidence.BYTECODE)
                .where("LoanAssembler.assemble").build();
    }
}
