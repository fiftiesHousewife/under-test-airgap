package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.fallbacks;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

// A failure that changes nothing, met again and again, on a body holding no marker: the fallback that would leave
// out the markers the tries didn't confirm would send the body that failed again, so the required fields are sent
class SameBodyTest {

    @Test
    void sendsNoBodyItSentBefore() {
        final CreateTries tries = LoanCreate.tries(LoanCreate.fields(LoanCreate.field("productId", "integer", "1"),
                LoanCreate.field("groupId", "integer", "2"), LoanCreate.field("externalId", "string", "95174")));
        final List<String> sent = new ArrayList<>();
        for (int each = 0; each < 5; each++) {
            final Next next = tries.after(LoanCreate.failed(400,
                    "Failed data validation due to: not.a.valid.account."));
            sent.add(next.getStep() + " " + next.getBody());
        }

        assertThat(sent).containsExactly("SEND {}", "STOPPED {}", "STOPPED {}", "STOPPED {}", "STOPPED {}");
    }
}
