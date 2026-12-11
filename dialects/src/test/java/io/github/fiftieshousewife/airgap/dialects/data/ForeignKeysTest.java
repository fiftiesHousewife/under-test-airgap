package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

// A database's keys are read once, named in its own database, and read again after a statement that may change a
// schema
class ForeignKeysTest {

    private static Map<String, Set<String>> keys(final AtomicInteger reads) {
        reads.incrementAndGet();
        return Collections.singletonMap("groups", new HashSet<>(Collections.singletonList("messages")));
    }

    @Test
    void readsEachDatabasesKeysOnceUntilItsSchemaChanges() {
        final AtomicInteger reads = new AtomicInteger();
        ForeignKeys.ran("drop table x");
        final Set<String> tied = ForeignKeys.tiedTo("keys_read/groups", ignoredDatabase -> keys(reads));
        ForeignKeys.tiedTo("keys_read/messages", ignoredDatabase -> keys(reads));
        final int beforeChange = reads.get();
        ForeignKeys.ran("select 1");
        ForeignKeys.tiedTo("keys_read/groups", ignoredDatabase -> keys(reads));
        ForeignKeys.ran("  ALTER TABLE messages ADD COLUMN body varchar(9)");
        ForeignKeys.tiedTo("keys_read/groups", ignoredDatabase -> keys(reads));
        assertAll(
                () -> assertThat(tied).containsExactly("keys_read/messages"),
                () -> assertThat(beforeChange).isEqualTo(1),
                () -> assertThat(reads.get()).isEqualTo(2));
    }

    @Test
    void readsTheKeysEitherWay() throws Exception {
        final Map<String, Set<String>> keys = ForeignKeys.readFrom(new RecordingDatabase(
                Collections.singletonList(new String[] {"MESSAGES", "groups"})));
        assertAll(
                () -> assertThat(keys.get("messages")).containsExactly("groups"),
                () -> assertThat(keys.get("groups")).containsExactly("MESSAGES"));
    }
}
