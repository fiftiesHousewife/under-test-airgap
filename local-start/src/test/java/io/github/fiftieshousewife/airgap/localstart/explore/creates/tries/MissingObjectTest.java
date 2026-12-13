package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A name a 400 says must be sent that is an object the document gives the fields of, as "client" holds client.id
class MissingObjectTest {

    @Test
    void addsTheFieldsOfAnObjectA400SaysMustBeSentNotTheObjectAsText() {
        final CreateTries tries = tries(fields(field("client.id", "integer", null),
                field("client.firstname", "string", null)));
        tries.after(failed(400, "error.idexists"));

        final Map<String, String> body = tries.after(TryOutcome.builder().status(400).text("{}")
                .missing(Collections.singletonMap("client", "string")).build()).getBody();

        assertThat(body).containsKeys("client.id", "client.firstname").doesNotContainKey("client");
    }
}
