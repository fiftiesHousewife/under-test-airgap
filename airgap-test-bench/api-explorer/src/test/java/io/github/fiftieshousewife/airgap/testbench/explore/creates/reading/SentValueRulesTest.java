package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A value the try's SQL found by a column a foreign key refers to shows the field refers to that table")
class SentValueRulesTest {

    @Test
    @DisplayName("The one field that sent the value refers to the table's column, from the SQL")
    void holdsTheFieldThatSentAFoundReferenceAsReferringToItsTable() {
        final CreateRequestRules model = read(tries(fields(field("officeId", "integer", "4"),
                field("name", "string", "a3k9"))),
                Lookup.builder().table("m_client").column("name").value("a3k9").unique(true).build());

        assertAll(
                () -> assertThat(model.effectiveRule(FieldPath.of("officeId"), RuleKind.REFERENCES,
                        RequestValues.none()))
                        .get()
                        .satisfies(rule -> assertThat(rule.getValues()).containsExactly("m_office.id"),
                                rule -> assertThat(rule.getSource()).isEqualTo(RuleSource.SQL)),
                () -> assertThat(model.effectiveRule(FieldPath.of("name"), RuleKind.REFERENCES, RequestValues.none()))
                        .isEmpty());
    }

    @Test
    @DisplayName("A value two fields sent is tied to neither")
    void tiesAFoundReferenceSeveralFieldsSentToNone() {
        final CreateRequestRules model = read(tries(fields(field("officeId", "integer", "4"),
                field("staffId", "integer", "4"))));

        assertThat(model.effectiveRule(FieldPath.of("officeId"), RuleKind.REFERENCES, RequestValues.none())).isEmpty();
    }

    private static CreateRequestRules read(final CreateTries tries, final Lookup... others) {
        final CreateRequestRules model = new CreateRequestRules();
        final TryOutcome.TryOutcomeBuilder read = TryOutcome.builder()
                .status(400)
                .text("{}")
                .lookup(Lookup.builder().table("m_office").column("id").value("4").found(true).referred(true).build());
        List.of(others).forEach(read::lookup);
        new TriedRules(model, "POST /clients", (ignored, ignoredPaths) -> List.of())
                .added(read.build(), Map.of(), tries);
        return model;
    }
}
