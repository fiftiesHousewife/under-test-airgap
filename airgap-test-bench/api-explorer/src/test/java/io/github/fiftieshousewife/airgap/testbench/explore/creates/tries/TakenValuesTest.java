package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The values the code takes are offered to each text field, matched by the last part of its name, whose value isn't
// among them; not to a field of another type, nor to one sent a value the code takes; and to a field holding one of
// them, those after it
class TakenValuesTest {

    @Test
    void offersTheValuesOnlyToTextFieldsSentAValueTheCodeDoesNotTake() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("items.rule", field("items.rule", "string", "PENALTY"));
        fields.put("kind", field("kind", "string", "FEE"));
        fields.put("accountingRule", field("accountingRule", "integer", "1"));
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("items.rule", "PENALTY");
        sent.put("kind", "FEE");
        sent.put("accountingRule", "1");
        final Map<String, List<String>> taken = new LinkedHashMap<>();
        taken.put("items.rule", Arrays.asList("DUE_FEE", "DUE_PENALTY"));
        taken.put("kind", Arrays.asList("FEE", "PENALTY"));
        taken.put("accountingRule", Collections.singletonList("NONE"));

        assertThat(TakenValues.offers(fields, sent, TryOutcome.builder().codeValues(taken).build()))
                .containsOnlyKeys("items.rule").containsEntry("items.rule",
                        new LinkedHashSet<>(Arrays.asList("DUE_FEE", "DUE_PENALTY")));
    }

    // Reference data kept in code: a number field is sent the ids an enum's constants hold, not their names
    @Test
    @DisplayName("A field left out and sent again is offered its own example first, where the code's set holds it")
    void offersAFieldLeftOutItsExampleFirst() {
        final Map<String, Field> fields = Map.of("locale", field("locale", "string", "en"));

        assertThat(TakenValues.offers(fields, Map.of(), TryOutcome.builder()
                .codeValues(Map.of("locale", Arrays.asList("aa", "ab", "en", "eo")))
                .build()).get("locale")).containsExactly("en", "aa", "ab", "eo");
    }

    @Test
    void sendsANumberFieldTheValuesTheCodeTakesWhenEachIsANumber() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("type", field("type", "integer", "1"));
        fields.put("accountingRule", field("accountingRule", "integer", "1"));
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("type", "1");
        sent.put("accountingRule", "1");
        final Map<String, List<String>> taken = new LinkedHashMap<>();
        taken.put("type", Arrays.asList("0", "2"));
        taken.put("accountingRule", Collections.singletonList("NONE"));

        assertThat(TakenValues.offers(fields, sent, TryOutcome.builder().codeValues(taken).build()))
                .containsOnlyKeys("type").containsEntry("type", new LinkedHashSet<>(Arrays.asList("0", "2")));
    }

    @Test
    void offersAFieldHoldingOneOfTheValuesThoseAfterItAndNoneAfterTheLast() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("deliveryMethod", field("deliveryMethod", "string", null));
        fields.put("channel", field("channel", "string", null));
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("deliveryMethod", "sms");
        sent.put("channel", "email");
        final Map<String, List<String>> taken = new LinkedHashMap<>();
        taken.put("deliveryMethod", Arrays.asList("sms", "email"));
        taken.put("channel", Arrays.asList("sms", "email"));

        assertThat(TakenValues.after(fields, sent, TryOutcome.builder().codeValues(taken).build()))
                .containsOnlyKeys("deliveryMethod").containsEntry("deliveryMethod",
                        new LinkedHashSet<>(Collections.singletonList("email")));
    }

    // A failure quoting a value another field was sent is about that field, so a rule's value doesn't move on to a
    // second rule's, as a list's rules must differ
    @Test
    void movesNoValueOnWhenTheFailureQuotesAnotherFieldsValue() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("order.rule", field("rule", "string", null));
        fields.put("transactionType", field("transactionType", "string", null));
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("order.rule", "DUE_PENALTY");
        sent.put("transactionType", "agaxo4");
        final Map<String, List<String>> taken = Map.of("order.rule", Arrays.asList("DUE_PENALTY", "DUE_FEE"));

        assertThat(TakenValues.after(fields, sent, TryOutcome.builder().codeValues(taken)
                .text("Invalid transactionType 'agaxo4'. Supported values: [DEFAULT, REPAYMENT]").build())).isEmpty();
    }
}
