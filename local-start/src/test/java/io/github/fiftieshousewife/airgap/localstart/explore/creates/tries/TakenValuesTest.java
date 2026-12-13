package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The values the code takes are offered to each text field, matched by the last part of its name, whose value isn't
// among them; not to a field of another type, nor to one sent a value the code takes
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
        taken.put("rule", Arrays.asList("DUE_FEE", "DUE_PENALTY"));
        taken.put("kind", Arrays.asList("FEE", "PENALTY"));
        taken.put("accountingRule", Collections.singletonList("NONE"));

        assertThat(TakenValues.offers(fields, sent, TryOutcome.builder().codeValues(taken).build()))
                .containsOnlyKeys("items.rule").containsEntry("items.rule",
                        new LinkedHashSet<>(Arrays.asList("DUE_FEE", "DUE_PENALTY")));
    }
}
