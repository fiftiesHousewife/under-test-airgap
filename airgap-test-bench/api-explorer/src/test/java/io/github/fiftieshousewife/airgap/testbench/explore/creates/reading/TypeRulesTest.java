package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The type a message shows a field takes is a rule, and the next try sends the plain value of the type"
        + " the firmest rule holds")
class TypeRulesTest {

    private final CreateTries tries = tries(fields(field("officeId", "string", "a3k9"),
            field("reference", "string", "b7m2"), field("amount", "string", "c4p8")));

    @Test
    @DisplayName("A reader's message naming a Java type, the JDK's naming a UUID, and a sentence saying a value isn't"
            + " a valid number")
    void typesEachFieldAMessageShowsTheTypeOf() {
        final CreateRequestRules model = new CreateRequestRules();
        final TryOutcome next = added(model, TryOutcome.builder().status(400)
                .text("Amount is not a valid number.")
                .thrown("Cannot deserialize value of type `java.lang.Long` from String \"a3k9\"\n"
                        + "Invalid UUID string: b7m2")
                .build());

        assertAll(
                () -> assertThat(next.getTyped()).containsOnly(Map.entry("officeId", "1"),
                        Map.entry("reference", "00000000-0000-4000-8000-000000000001"), Map.entry("amount", "1")),
                () -> assertThat(model.effectiveRule(FieldPath.of("officeId"), RuleKind.TYPE, RequestValues.none()))
                        .get()
                        .satisfies(rule -> assertThat(rule.getValues()).containsExactly("integer"),
                                rule -> assertThat(rule.getSource()).isEqualTo(RuleSource.MESSAGE)));
    }

    @Test
    @DisplayName("A type the bytecode holds for the field outranks the type a message shows")
    void sendsThePlainValueOfTheFirmestType() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(Rule.builder()
                .fieldPath("officeId")
                .keyword("type")
                .value("boolean")
                .source(RuleSource.BYTECODE)
                .readAt("PostOfficesRequest")
                .build()));

        assertThat(added(model, TryOutcome.builder().status(400)
                .text("Cannot deserialize value of type `java.lang.Long` from String \"a3k9\"")
                .build()).getTyped()).containsOnly(Map.entry("officeId", "true"));
    }

    @Test
    @DisplayName("A document typing the field as text, which a reader of a number still takes, leaves the message's"
            + " type to decide its value")
    void sendsTheMessagesPlainValueWhereTheFirmerTypeIsText() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(Rule.builder()
                .fieldPath("officeId")
                .keyword("type")
                .value("string")
                .source(RuleSource.API_DOCUMENT)
                .readAt("POST /offices")
                .build()));

        assertThat(added(model, TryOutcome.builder().status(400)
                .text("Cannot deserialize value of type `java.lang.Long` from String \"a3k9\"")
                .build()).getTyped()).containsOnly(Map.entry("officeId", "1"));
    }

    private TryOutcome added(final CreateRequestRules model, final TryOutcome read) {
        return new TriedRules(model, "POST /offices", (ignored, ignoredPaths) -> List.of())
                .added(read, Map.of(), tries);
    }
}
