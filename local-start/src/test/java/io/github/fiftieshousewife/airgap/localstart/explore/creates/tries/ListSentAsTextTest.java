package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field sent as text that the code reads as a list, as a failed read shows: sent again as a list of one item
class ListSentAsTextTest {

    @Test
    void sendsAFieldTheCodeReadsAsAListAsItsFirstItem() {
        final CreateTries tries = tries(fields(field("loans", "string", null)));
        final Map<String, String> body = tries.after(TryOutcome.builder().status(500).text("{}")
                .missing(Collections.singletonMap("loans", "array")).build()).getBody();

        assertThat(body).containsKey("loans[0]").doesNotContainKey("loans");
    }
}
