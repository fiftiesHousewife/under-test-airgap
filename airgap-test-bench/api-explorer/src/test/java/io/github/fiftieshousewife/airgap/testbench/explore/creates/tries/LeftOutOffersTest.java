package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The values the code takes are offered to a field left out only once a failure names it, as leaving it out may be
// what worked
class LeftOutOffersTest {

    @Test
    @DisplayName("A field left out is sent none of the values the code takes, until a failure names it")
    void sendsAFieldLeftOutTheCodesValuesOnlyOnceAFailureNamesIt() {
        final CreateTries tries = tries(fields());
        tries.after(failed(400, "The parameter `locale` has an invalid language value en_GB"));
        LoanCreate.takes(tries, Map.of("locale", List.of("en", "fr")));
        final Next unnamed = tries.after(TryOutcome.builder()
                .status(404)
                .text("Code value with identifier 10")
                .build());
        final Next named = tries.after(TryOutcome.builder().status(400).text("The parameter `locale` is mandatory.")
                .build());

        assertAll(
                () -> assertThat(unnamed.getBody()).doesNotContainKey("locale"),
                () -> assertThat(named.getBody()).containsKey("locale"));
    }
}
