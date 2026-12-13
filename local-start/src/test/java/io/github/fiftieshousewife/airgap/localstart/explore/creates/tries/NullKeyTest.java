package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import org.junit.jupiter.api.Test;

// A name the application's code read a value by, at the line a NullPointerException was thrown at (see NullKeys)
class NullKeyTest {

    private static final String NOT_IN_GROUP = "Client with identifier 2 is not in Group with identifier 3";

    @Test
    void sendsAgainADroppedFieldTheCodeReadANullBy() {
        final CreateTries tries = tries(fields(field("reschedulingType", "integer", "2")));
        tries.after(failed(403, NOT_IN_GROUP));
        tries.after(failed(403, NOT_IN_GROUP));

        assertThat(tries.after(TryOutcome.builder().status(500).text("{}")
                .missing(Collections.singletonMap("reschedulingType", "integer")).build()).getBody())
                .containsEntry("reschedulingType", "2");
    }

    @Test
    void addsAFieldTheDocumentDoesNotGiveThatTheCodeReadANullByAPlainValueOfItsType() {
        final CreateTries tries = tries(fields());

        assertThat(tries.after(TryOutcome.builder().status(500).text("{}")
                .missing(Collections.singletonMap("allowAttributeOverrides.inArrearsTolerance", "boolean")).build())
                .getBody())
                .containsEntry("allowAttributeOverrides.inArrearsTolerance", "true");
    }

    // The operation's own schema lacks the field, but the document gives a field of that name an example elsewhere
    @Test
    void addsAFieldTheOperationDoesNotGiveTheExampleTheDocumentGivesItsNameElsewhere() {
        final CreateTries tries = tries(fields(field("name", "string", "Web")));

        assertThat(tries.after(TryOutcome.builder().status(500).text("{}")
                .missing(Collections.singletonMap("monthDayFormat", "string"))
                .documented(Collections.singletonMap("monthDayFormat", "dd MMMM")).build()).getBody())
                .containsEntry("monthDayFormat", "dd MMMM");
    }

    @Test
    void addsATextFieldTheDocumentDoesNotGiveThatTheCodeReadANullBy() {
        final CreateTries tries = tries(fields(field("name", "string", "Web")));

        assertThat(tries.after(TryOutcome.builder().status(500).text("{}")
                .missing(Collections.singletonMap("config", "string")).build()).getBody())
                .containsKeys("name", "config");
    }
}
