package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A lookup that found no row, by the plain number several fields send as their code parses each as a number, can't be
// tied to one of them: the next try sends one of them a number marker, so the SQL shows whether the lookup followed it
class SharedNumberLookupTest {

    private static final Pattern WHOLE = Pattern.compile("\\d+");

    private static void parsedAsNumbers(final CreateTries tries) {
        for (final String name : new String[] {"fromAccountId", "fromOfficeId"}) {
            tries.after(TryOutcome.builder().status(500).text("{\"status\": 500}").thrown(String.format(Locale.ROOT,
                    "java.lang.NumberFormatException: For input string: \"%s\"", tries.body().get(name))).build());
        }
    }

    @Test
    void sendsOneOfTheFieldsSendingThePlainNumberANumberMarker() {
        final CreateTries tries = tries(fields(field("fromAccountId", "string", null),
                field("fromOfficeId", "string", null)));
        parsedAsNumbers(tries);

        assertThat(tries.after(failed(404, "Loan with identifier 1 does not exist", reference("m_loan", "1")))
                .getBody().entrySet().stream().filter(each -> each.getKey().startsWith("from"))
                .filter(each -> WHOLE.matcher(each.getValue()).matches() && !"1".equals(each.getValue()))
                .map(Map.Entry::getKey).collect(Collectors.toList())).containsExactly("fromAccountId");
    }
}
