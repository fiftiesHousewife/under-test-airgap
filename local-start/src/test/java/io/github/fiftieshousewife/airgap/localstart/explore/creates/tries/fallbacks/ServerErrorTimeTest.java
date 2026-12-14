package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.fallbacks;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

// A server error's body holds the time it was sent, as a framework's default error body does: the same error at a
// later time is the failure met before: its field's other values are tried once, then the tries fall back and stop
class ServerErrorTimeTest {

    @Test
    void takesTheSameServerErrorAtALaterTimeForTheFailureMetBefore() {
        final CreateTries tries = LoanCreate.tries(LoanCreate.fields(Field.builder().name("accountingRule")
                .type("string").example("ACCRUAL").allowed(Arrays.asList("NONE", "ACCRUAL")).required(true).build()));
        final List<String> sent = new ArrayList<>();
        for (int each = 0; each < 5; each++) {
            final Next next = tries.after(LoanCreate.failed(500,
                    serverError("2026-12-14T17:33:1" + each + ".565+00:00")));
            sent.add(next.getStep() + " " + (next.getBody() == null ? "" : next.getBody().get("accountingRule")));
        }

        assertThat(sent).containsExactly("SEND NONE", "SEND ACCRUAL", "SEND ACCRUAL", "STOPPED null", "STOPPED null");
    }

    private static String serverError(final String time) {
        return String.format(Locale.ROOT, "{\"timestamp\":\"%s\",\"status\":500,\"error\":\"Internal Server Error\","
                + "\"path\":\"/api/loanproducts\"}", time);
    }
}
