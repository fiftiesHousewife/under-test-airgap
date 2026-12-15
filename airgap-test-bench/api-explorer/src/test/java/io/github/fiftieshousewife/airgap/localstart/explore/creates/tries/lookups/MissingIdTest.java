package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A failure that says the row a value identifies doesn't exist is about the field that sent the value, even where the
// value is the document's example and not one of the run's markers
class MissingIdTest {

    private static final String MISSING = "{\"developerMessage\":\"The requested resource is not available.\","
            + "\"errors\":[{\"defaultUserMessage\":\"Code value with identifier 10 does not exist for a code with name "
            + "AssetAccountTags\"}]}";

    @Test
    void leavesOutAnOptionalFieldWhoseExampleIdentifiesNoRowAndKeepsTheRest() {
        final CreateTries tries = tries(fields(field("name", "string", "Cash at Bangalore"),
                field("tagId", "integer", "10")));
        tries.after(failed(400, "The parameter `externalId` is invalid."));

        final Map<String, String> body = tries.after(failed(404, MISSING)).getBody();

        assertThat(body).doesNotContainKey("tagId").containsKey("name");
    }
}
