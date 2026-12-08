package io.github.fiftieshousewife.airgap.localstart.openapi;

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
        sent.put("groupId", "1");
        sent.put("officeId", "1");
        sent.put("loanProductId", "1");
        sent.put("staffId", "2");
        sent.put("clientTypeId", "1");
        sent.put("transactionProcessingStrategyCode", "true");
        final String response = "{\"errors\": [{\"developerMessage\": \"Group with identifier 1 does not exist\"},"
                + " {\"developerMessage\": \"Loan product with identifier 1 does not exist\"},"
                + " {\"developerMessage\": \"Staff with identifier 3 does not exist\"},"
                + " {\"developerMessage\": \"Code value with identifier 1 does not exist for a code with name"
                + " ClientType\"}, {\"developerMessage\": \"Loan transaction processing strategy with code true"
                + " does not exist\"}]}";
        assertThat(MissingRows.named(response, sent)).containsExactly("groupId", "loanProductId", "clientTypeId",
                "transactionProcessingStrategyCode");
    }

    // A response may give the id with no word for it before
    @Test
    void namesAFieldWhoseIdTheResponseGivesWithNoWordForIt() {
        assertThat(MissingRows.named("{\"developerMessage\": \"PaymentType with 19 does not exist\"}",
                Collections.singletonMap("paymentTypeId", "19"))).containsExactly("paymentTypeId");
    }
}
