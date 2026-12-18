package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The code's checks on a field the try lacked decide the values the field is sent")
class LackedFieldChecksTest {

    @Test
    @DisplayName("A closed set the code checks a field the try didn't send against becomes the field's candidates")
    void holdsTheClosedSetOfAFieldTheTryLacked() {
        final CreateTries tries = tries(fields(field("name", "string", "a3k9")));

        new TriedRules(tries.model(), "POST /loans", (ignored, ignoredPaths) -> List.of()).added(
                TryOutcome.builder()
                        .status(400)
                        .text("{}")
                        .missing(Map.of("frequency", "integer"))
                        .build(),
                Map.of("frequency", new Declared(true, Map.of(), List.of("0", "1", "2"))),
                tries);

        assertThat(tries.model().candidates(FieldPath.of("frequency"), RequestValues.of(tries.body())))
                .containsExactly("0", "1", "2");
    }
}
