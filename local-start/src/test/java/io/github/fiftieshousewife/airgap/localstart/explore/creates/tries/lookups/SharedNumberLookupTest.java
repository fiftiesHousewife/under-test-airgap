package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Fields the code parses as numbers are each sent a plain number no other field holds, so a lookup that found no row by
// one of them is tied to that field alone: only it is sent a number marker next
class SharedNumberLookupTest {

    private static void parsedAsNumbers(final CreateTries tries) {
        for (final String name : new String[] {"fromAccountId", "fromOfficeId"}) {
            tries.after(TryOutcome.builder().status(500).text("{\"status\": 500}").thrown(String.format(Locale.ROOT,
                    "java.lang.NumberFormatException: For input string: \"%s\"", tries.body().get(name))).build());
        }
    }

    @Test
    void sendsEachFieldParsedAsANumberItsOwnAndChangesOnlyTheOneALookupMissedBy() {
        final CreateTries tries = tries(fields(field("fromAccountId", "string", null),
                field("fromOfficeId", "string", null)));
        parsedAsNumbers(tries);
        final Map<String, String> before = tries.body();

        final Map<String, String> after = tries.after(failed(404, "Loan with identifier 1 does not exist",
                reference("m_loan", "1"))).getBody();

        assertAll(() -> assertThat(before).containsEntry("fromAccountId", "1").containsEntry("fromOfficeId", "2"),
                () -> assertThat(after).containsEntry("fromOfficeId", "2")
                        .doesNotContainEntry("fromAccountId", "1"));
    }
}
