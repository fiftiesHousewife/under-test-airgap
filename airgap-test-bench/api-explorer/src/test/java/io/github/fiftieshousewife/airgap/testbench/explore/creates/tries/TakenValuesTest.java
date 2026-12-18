package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("After a failure, each field is offered the value its create's rules choose")
class TakenValuesTest {

    private static Rule closedSet(final String path, final String... values) {
        return Rule.builder()
                .fieldPath(path)
                .keyword("enum")
                .values(List.of(values))
                .source(RuleSource.BYTECODE)
                .readAt("a.Charges.create")
                .build();
    }

    static TakenValues takenFrom(final Map<String, Field> fields, final Rule... rules) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(rules));
        final Map<String, String> types = new LinkedHashMap<>();
        fields.forEach((name, field) -> types.put(name, field.getType()));
        return new TakenValues(fields, BodyValues.of(types, model));
    }

    static Map<String, Field> fieldsOf(final Field... fields) {
        final Map<String, Field> byName = new LinkedHashMap<>();
        List.of(fields).forEach(field -> byName.put(field.getName(), field));
        return byName;
    }

    @Test
    @DisplayName("A field sent a value outside its closed set is offered the first value of the set its type takes")
    void offersTheFirstValueOfTheSetTheFieldsTypeTakes() {
        final Map<String, Field> fields = fieldsOf(
                field("items.rule", "string", "PENALTY"),
                field("kind", "string", "FEE"),
                field("accountingRule", "integer", "1"),
                field("type", "integer", "1"));
        final TakenValues taken = takenFrom(
                fields,
                closedSet("items.rule", "DUE_FEE", "DUE_PENALTY"),
                closedSet("kind", "FEE", "PENALTY"),
                closedSet("accountingRule", "NONE"),
                closedSet("type", "0", "2"));
        final Map<String, String> sent = Map.of("items.rule", "PENALTY", "kind", "FEE", "accountingRule", "1",
                "type", "1");

        assertThat(taken.offers(sent, TryOutcome.builder().build()))
                .containsOnly(Map.entry("items.rule", "DUE_FEE"), Map.entry("type", "0"));
    }

    @Test
    @DisplayName("A field left out and sent again is offered its own example, where its closed set holds it")
    void offersAFieldLeftOutItsExample() {
        final Map<String, Field> fields = fieldsOf(field("locale", "string", "en"));

        assertThat(takenFrom(fields, closedSet("locale", "aa", "ab", "en", "eo"))
                        .offers(Map.of(), TryOutcome.builder().build()))
                .containsOnly(Map.entry("locale", "en"));
    }

    @Test
    @DisplayName("A field holding a value of its set is offered the next not yet sent, and none after the last")
    void offersTheNextValueNotYetSent() {
        final Map<String, Field> fields = fieldsOf(
                field("deliveryMethod", "string", null),
                field("channel", "string", null));
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(
                closedSet("deliveryMethod", "sms", "email"),
                closedSet("channel", "sms", "email")));
        final BodyValues rules = BodyValues.of(Map.of("deliveryMethod", "string", "channel", "string"), model);
        rules.sent("deliveryMethod", "sms");
        rules.sent("channel", "sms");
        rules.sent("channel", "email");

        assertThat(new TakenValues(fields, rules)
                        .after(Map.of("deliveryMethod", "sms", "channel", "email"), TryOutcome.builder().build()))
                .containsOnly(Map.entry("deliveryMethod", "email"));
    }

    @Test
    @DisplayName("No value moves on when the failure quotes a value another field was sent, as it is about that field")
    void movesNoValueOnWhenTheFailureQuotesAnotherFieldsValue() {
        final Map<String, Field> fields = fieldsOf(
                field("order.rule", "string", null),
                field("transactionType", "string", null));
        final TryOutcome quoting = TryOutcome.builder()
                .text("Invalid transactionType 'agaxo4'. Supported values: [DEFAULT, REPAYMENT]")
                .build();

        assertThat(takenFrom(fields, closedSet("order.rule", "DUE_PENALTY", "DUE_FEE"))
                        .after(Map.of("order.rule", "DUE_PENALTY", "transactionType", "agaxo4"), quoting))
                .isEmpty();
    }

    @Test
    @DisplayName("A field holding a value outside those the code compared it with is offered the first of them")
    void offersAValueTheCodeComparedTheFieldWith() {
        final Map<String, Field> fields = fieldsOf(field("validFrom", "string", null));
        final Rule compared = Rule.builder()
                .fieldPath("validFrom")
                .keyword("examples")
                .values(List.of("29 June 2026"))
                .source(RuleSource.COMPARISON)
                .readAt("71")
                .build();

        assertThat(takenFrom(fields, compared)
                        .offers(Map.of("validFrom", "12 December 2026"), TryOutcome.builder().build()))
                .containsOnly(Map.entry("validFrom", "29 June 2026"));
    }

    @Test
    @DisplayName("A field whose value refers to a table's rows keeps the row it holds over a value the code compared it"
            + " with")
    void keepsTheRowAReferringFieldHoldsOverACodesComparison() {
        final Rule compared = Rule.builder().fieldPath("productId").keyword("examples").values(List.of("1"))
                .source(RuleSource.COMPARISON).readAt("73").build();
        final Rule referred = Rule.builder()
                .fieldPath("productId")
                .keyword("references")
                .values(List.of("m_product.id"))
                .source(RuleSource.BYTECODE)
                .readAt("a.Assembler.assembleFrom")
                .build();

        assertThat(takenFrom(fieldsOf(field("productId", "integer", "1")), compared, referred)
                .offers(Map.of("productId", "2"), TryOutcome.builder().text("submittedOnDate").build()))
                .doesNotContainKey("productId");
    }
}
