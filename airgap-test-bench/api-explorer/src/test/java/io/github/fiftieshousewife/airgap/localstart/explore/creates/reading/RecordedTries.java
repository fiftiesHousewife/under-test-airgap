package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;

// A failed try read from lines of the SQL record kept beside this class, against a schema's tables
final class RecordedTries {

    private RecordedTries() {
    }

    static TryOutcome failed(final String file, final Collection<Table> tables, final Collection<String> markers)
            throws IOException {
        try (InputStream lines = RecordedTries.class.getResourceAsStream(file)) {
            return new TryReading(tables).of(TrySent.builder().status(500).text("")
                    .lines(new String(TryReadingTest.readAll(lines), StandardCharsets.UTF_8)).build(), markers);
        }
    }
}
