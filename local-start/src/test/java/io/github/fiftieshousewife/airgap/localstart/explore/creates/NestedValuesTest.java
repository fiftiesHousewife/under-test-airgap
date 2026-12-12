package io.github.fiftieshousewife.airgap.localstart.explore.creates;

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
}
