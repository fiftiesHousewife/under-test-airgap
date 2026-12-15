package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.fallbacks;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

// A failure that changes nothing, on a field sent its example from a documented set: each other value of the set is
// sent in turn, the rest of the body kept, then the example again as the tries fall back. A field inside an object
// keeps its value. A failure not met before has values of its own to try, though an earlier one spent them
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

    @Test
    void triesTheValuesAgainForAFailureNotMetBefore() {
        final Map<String, Field> fields = LoanCreate.fields(Field.builder().name("accountingRule").type("string")
                .example("ACCRUAL").allowed(Arrays.asList("NONE", "ACCRUAL")).required(true).build(),
                Field.builder().name("frequency").type("string").example("DAYS").allowed(IntStream.range(0, 12)
                        .mapToObj(each -> "EVERY_" + each).collect(Collectors.toList())).build());
        final CreateTries tries = LoanCreate.tries(fields);
        for (int each = 0; each < 9; each++) {
            tries.after(LoanCreate.failed(400, "Each payment allocation must hold 6 rules"));
        }

        final Map<String, String> body = tries.after(LoanCreate.failed(403,
                "GL account 1 is of type 1, expected one among [4]")).getBody();

        assertThat(body).containsEntry("accountingRule", "NONE");
    }
}
