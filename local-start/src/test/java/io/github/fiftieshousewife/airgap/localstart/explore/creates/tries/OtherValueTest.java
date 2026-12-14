package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A failure that changes nothing, on a field sent its example from a documented set: each other value of the set is
// sent in turn, the rest of the body kept, then the example again as the tries fall back. A field inside an object
// keeps its value
class OtherValueTest {

    @Test
    void sendsEachOtherValueOfTheFieldsSetThenItsExampleAgain() {
        final Map<String, Field> fields = LoanCreate.fields(Field.builder().name("accountingRule").type("string")
                .example("ACCRUAL").allowed(Arrays.asList("NONE", "ACCRUAL", "CASH")).required(true).build(),
                Field.builder().name("charge.timing").type("string").example("DUE").allowed(Arrays.asList("DUE",
                        "PAID", "WAIVED")).build());
        final CreateTries tries = LoanCreate.tries(fields);
        final List<String> sent = new ArrayList<>();

        for (int each = 0; each < 3; each++) {
            final Map<String, String> body = tries.after(LoanCreate.failed(403,
                    "GL account 1 is of type 1, expected one among [4]")).getBody();
            sent.add(body.get("accountingRule") + " " + body.get("charge.timing"));
        }

        assertThat(sent).containsExactly("NONE DUE", "CASH DUE", "ACCRUAL DUE");
    }
}
