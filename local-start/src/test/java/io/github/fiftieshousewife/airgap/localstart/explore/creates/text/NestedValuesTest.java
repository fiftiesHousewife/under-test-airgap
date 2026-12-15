package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Values of fields the document doesn't give, put into the body it shapes by their paths
class NestedValuesTest {

    @Test
    void putsEachValueAtItsPathTypedAsItReads() {
        final Map<String, String> extra = new LinkedHashMap<>();
        extra.put("overrides.inArrearsTolerance", "true");
        extra.put("graceDays", "7");
        extra.put("note", "ag34vv");

        assertThat(NestedValues.with("{\"overrides\":{\"interestType\":true}}", extra)).isEqualTo("{\"overrides\":"
                + "{\"interestType\":true,\"inArrearsTolerance\":true},\"graceDays\":7,\"note\":\"ag34vv\"}");
    }

    @Test
    void growsAListToTheItemAnIndexedPathNamesCopyingItsFirstItem() {
        final Map<String, String> extra = new LinkedHashMap<>();
        extra.put("allocations.order[1].rule", "DUE_FEE");
        extra.put("allocations.order[1].position", "2");

        assertThat(NestedValues.with("{\"allocations\":[{\"kind\":\"DEFAULT\",\"order\":[{\"rule\":\"DUE_PENALTY\","
                + "\"position\":1}]}]}", extra)).isEqualTo("{\"allocations\":[{\"kind\":\"DEFAULT\",\"order\":["
                + "{\"rule\":\"DUE_PENALTY\",\"position\":1},{\"rule\":\"DUE_FEE\",\"position\":2}]}]}");
    }

    @Test
    void leavesABodyThatIsntJsonAsItIs() {
        assertThat(NestedValues.with("7K2QX", Map.of("token", "7K2QX"))).isEqualTo("7K2QX");
    }
}
