package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// An operation saved as a JPA provider saves it, naming its bank account by an id the try sent, with no read first:
// the INSERT failed as no bank account had that id, so the account is a lookup that found nothing
class MissingParentsTest {

    private static final List<Table> TABLES = Collections.singletonList(new Table("operation",
            Collections.emptyList(), Collections.singletonList(ForeignKey.builder().table("operation")
            .column("bank_account_id").refersTo("bank_account").referredColumn("id").build())));

    private static List<Lookup> lookups(final List<String> markers) throws IOException {
        try (InputStream lines = MissingParentsTest.class.getResourceAsStream("operation-parent-missing.jsonl")) {
            return new TryReading(TABLES).of(TrySent.builder().status(500).text("")
                    .lines(new String(TryReadingTest.readAll(lines), StandardCharsets.UTF_8)).build(), markers)
                    .getLookups();
        }
    }

    @Test
    void readsTheMarkerAFailedInsertWroteToAForeignKeyAsALookupOfTheTableItRefersTo() throws IOException {
        assertThat(lookups(Arrays.asList("4964129", "agemd9"))).singleElement().satisfies(lookup -> assertAll(
                () -> assertThat(lookup.getTable()).isEqualTo("bank_account"),
                () -> assertThat(lookup.getColumn()).isEqualTo("id"),
                () -> assertThat(lookup.getValue()).isEqualTo("4964129"),
                () -> assertThat(lookup.isFound()).isFalse(),
                () -> assertThat(lookup.isReferred()).isTrue()));
    }

    @Test
    void readsNothingWhenTheValueInTheForeignKeyWasntSentByTheTry() throws IOException {
        assertThat(lookups(Collections.singletonList("agemd9"))).isEmpty();
    }
}
