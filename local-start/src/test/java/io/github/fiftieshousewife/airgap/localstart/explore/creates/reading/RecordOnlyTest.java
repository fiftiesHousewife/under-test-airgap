package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A try whose only INSERT is the application's record of the command, which binds the body as one text beside the
// office's id and a false the body sent too: values as common as those don't show the record is the row the create
// made, so the try made no row of its own
class RecordOnlyTest {

    @Test
    void readsNoTableWhereTheOnlyValuesSentThatAnInsertBoundAreCommonOnes() throws IOException {
        assertThat(new TryReading(Collections.emptyList()).of(TryReadingTest.sent(200, "command-only.jsonl"),
                Arrays.asList("1", "false", "Client_FirstName")).getMadeIn()).isNull();
    }
}
