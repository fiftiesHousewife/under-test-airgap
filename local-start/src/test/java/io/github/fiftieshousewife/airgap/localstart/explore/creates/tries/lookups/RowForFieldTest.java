package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A tax component's two accounts, each looked up by its marker in the same table by the same conditions: the row made
// with SQL for the debit account goes to it alone, and the credit account asks for a row of its own, as the
// application checks each account's type against the type the body sends for it
class RowForFieldTest {

    private static final String MISSING = "General Ledger account with identifier %s does not exist";

    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final CreateTries tries;

    RowForFieldTest() {
        fields.put("debitAccountId", Field.builder().name("debitAccountId").type("integer").required(true).build());
        fields.put("creditAccountId", Field.builder().name("creditAccountId").type("integer").required(true).build());
        tries = new CreateTries(fields, ignored -> Optional.empty(), new FirstBodies(new UniqueValueMarkers(),
                LocalDate.of(2026, 12, 12), "test").of("POST /taxes/component", fields.values()));
    }

    private Next missed(final String field) {
        final String marker = tries.body().get(field);
        return tries.after(failed(404, String.format(Locale.ROOT, MISSING, marker),
                reference("acc_gl_account", marker)));
    }

    @Test
    void sendsTheFieldThatAskedForARowTheIdOfTheRowMadeForIt() {
        missed("debitAccountId");

        assertThat(tries.rowMade("41").getBody()).containsEntry("debitAccountId", "41");
    }

    @Test
    void asksForARowOfItsOwnForAnotherFieldWhoseLookupHasTheSameConditions() {
        missed("debitAccountId");
        final String credit = tries.rowMade("41").getBody().get("creditAccountId");
        final Next next = missed("creditAccountId");

        assertAll(
                () -> assertThat(next.getStep()).isEqualTo(Next.Step.NEEDS_ROW),
                () -> assertThat(next.getNeeded().getValue()).isEqualTo(credit));
    }
}
