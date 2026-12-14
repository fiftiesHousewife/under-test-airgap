package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A try that made a row with a body of rows' ids and examples alone traces none of the values its INSERTs bound: its
// table is the one whose INSERT bound two or more of every value the body sent, not the request's record, which binds
// the body as one text, nor a notification binding one common id
class MadeByIdsTest {

    private static final List<String> BODY = Arrays.asList("2", "1", "en", "14 December 2026", "dd MMMM yyyy");

    @Test
    void readsTheTableOfTheInsertThatBoundTwoOfTheValuesTheBodySent() throws IOException {
        final TrySent sent = TryReadingTest.sent(200, "made-by-ids.jsonl");
        final TryReading reading = new TryReading(Collections.emptyList());
        assertAll(
                () -> assertThat(reading.of(sent, Collections.singletonList("en")).getMadeIn()).isNull(),
                () -> assertThat(reading.madeBy(sent, BODY)).contains("m_savings_account"),
                () -> assertThat(reading.madeBy(TryReadingTest.sent(200, "command-only.jsonl"),
                        Arrays.asList("1", "false", "Client_FirstName"))).isEmpty());
    }
}
