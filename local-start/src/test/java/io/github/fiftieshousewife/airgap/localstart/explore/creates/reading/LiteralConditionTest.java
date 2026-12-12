package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordLines;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A lookup of an active client by its id, the status written in the statement: the record keeps the literal's value
// beside the bound id, so the lookup's conditions hold the status as they would hold it bound
class LiteralConditionTest {

    private static final String MARKER = "1000003";

    @Test
    void holdsALiteralWrittenInTheLookupAmongItsConditions() {
        final List<Lookup> lookups = new TryReading(Collections.emptyList()).of(TrySent.builder().status(404)
                .text("").lines(RecordLines.activeClientLookup(MARKER)).build(), Collections.singleton(MARKER))
                .getLookups();

        assertThat(lookups).singleElement().satisfies(lookup -> assertThat(lookup.getConditions().getOwn())
                .containsEntry("status", "ACTIVE"));
    }
}
