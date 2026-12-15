package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A list a failure says must hold a count of items is grown to that count: each item after the first sent as an
// indexed path, its text fields the next of the values the code takes and its whole numbers counting up
class GrownListsTest {

    private static final String RULE = "allocations.order.allocationRule";
    private static final String POSITION = "allocations.order.position";
    private static final String TOO_FEW = "Each provided allocation must contain exactly 3 allocation rules, but 1 were"
            + " provided";

    private static GrownLists lists() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put(RULE, field(RULE, "string", "PENALTY"));
        fields.put(POSITION, field(POSITION, "integer", "1"));
        fields.put("allocations.kind", field("allocations.kind", "string", "DEFAULT"));
        return new GrownLists(fields.keySet(), name -> fields.get(name).getType());
    }

    @Test
    void readsTheListASentenceMentionsAFieldOfAndTheCountItMustHold() {
        assertThat(ListCount.of(TOO_FEW, lists().names())).isEqualTo(Collections.singletonMap("allocations.order", 3));
    }

    @Test
    void sendsEachItemAfterTheFirstWithTheNextValueTheCodeTakesAndACountingNumber() {
        final GrownLists lists = lists();
        lists.take(Collections.singletonMap("allocationRule",
                Arrays.asList("DUE_FEE", "DUE_PENALTY", "IN_ADVANCE_FEE")));
        final Map<String, String> sending = new LinkedHashMap<>();
        sending.put(RULE, "DUE_FEE");
        sending.put(POSITION, "1");

        assertAll(
                () -> assertThat(lists.grow(TOO_FEW, sending)).isTrue(),
                () -> assertThat(lists.items()).containsEntry("allocations.order[1].allocationRule", "DUE_PENALTY")
                        .containsEntry("allocations.order[2].allocationRule", "IN_ADVANCE_FEE")
                        .containsEntry("allocations.order[2].position", "3"),
                () -> assertThat(lists.grow(TOO_FEW, sending)).isFalse());
    }

    // The first item counts from 1 too, as a list whose orders must run from 1 to the count rejects the first item's
    // marker
    @Test
    void sendsTheFirstItemsWholeNumberAsOne() {
        final GrownLists lists = lists();
        final Map<String, String> sending = new LinkedHashMap<>();
        sending.put(RULE, "DUE_FEE");
        sending.put(POSITION, "3674459");
        lists.grow(TOO_FEW, sending);

        assertThat(lists.items()).containsEntry(POSITION, "1").containsEntry("allocations.order[1].position", "2")
                .doesNotContainKey(RULE);
    }
}
