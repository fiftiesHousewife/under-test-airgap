package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Table;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;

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

    static Next afterRead(final CreateTries tries, final TryOutcome outcome) {
        return tries.after(new TriedRules(new CreateRules(), "POST /loans", (ignored, ignoredPaths) -> List.of())
                .added(outcome, Map.of(), tries));
    }
}
