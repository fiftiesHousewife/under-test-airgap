package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field sent with the id a response says names no row is named, if its name holds the row's kind; one sent with
// another id, or for another kind, isn't.
class MissingRowsTest {

    @Test
    void namesEachFieldSentWithTheIdOfARowThatIsntThere() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("storeId", "1");
        sent.put("regionId", "1");
        sent.put("productLineId", "1");
        sent.put("staffId", "2");
        sent.put("shippingStrategyCode", "true");
        final String response = "{\"errors\": [{\"message\": \"Store with identifier 1 does not exist\"},"
                + " {\"message\": \"Product line with identifier 1 does not exist\"},"
                + " {\"message\": \"Staff with identifier 3 does not exist\"},"
                + " {\"message\": \"Shipping strategy with code true does not exist\"}]}";
        assertThat(MissingRows.named(response, sent)).containsExactly("storeId", "productLineId",
                "shippingStrategyCode");
    }

    // A response may give the id with no word for it before
    @Test
    void namesAFieldWhoseIdTheResponseGivesWithNoWordForIt() {
        assertThat(MissingRows.named("{\"message\": \"PaymentType with 19 does not exist\"}",
                Collections.singletonMap("paymentTypeId", "19"))).containsExactly("paymentTypeId");
    }
}
