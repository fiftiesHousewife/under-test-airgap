package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A change is kept at the statement after the one that made it, numbered, and replayed in order, each statement apart
class SchemaReplayTest {

    private static final List<String> BEFORE = Collections.singletonList("CREATE TABLE \"PUBLIC\".\"A\"(\"ID\" INT)");
    private static final List<String> AFTER = Arrays.asList("CREATE TABLE \"PUBLIC\".\"A\"(\"ID\" INT)",
            "CREATE TABLE \"PUBLIC\".\"B\"(\"ID\" INT)", "CREATE INDEX \"I\" ON \"PUBLIC\".\"B\"(\"ID\")");

    @Test
    void keepsAChangeAtTheNextStatementAndReplaysIt(@TempDir final Path folder) throws Exception {
        final File database = folder.resolve("bank").toFile();
        SchemaChanges.forgotten();
        final List<String> making = SchemaChanges.ran("create table b (id int)", database, () -> BEFORE);
        final List<String> after = SchemaChanges.ran("select 1", database, () -> AFTER);
        final RecordingDatabase replayed = RecordingDatabase.empty();
        final boolean any = SchemaReplay.replayed(replayed, new int[] {1},
                number -> folder.resolve("bank/~schema/" + number + ".sql").toFile());
        assertAll(
                () -> assertThat(making).containsExactly("bank/~schema@0"),
                () -> assertThat(after).containsExactly("bank/~schema@1"),
                () -> assertThat(any).isTrue(),
                () -> assertThat(replayed.ran()).containsExactlyElementsOf(AFTER.subList(1, 3)),
                () -> assertThat(SchemaReplay.replayed(replayed, new int[0], ignoredNumber -> database)).isFalse());
    }

    @Test
    void keepsNothingForAStatementThatChangedNothing(@TempDir final Path folder) throws Exception {
        final File database = folder.resolve("bank").toFile();
        SchemaChanges.forgotten();
        SchemaChanges.ran("drop table if exists none", database, () -> BEFORE);
        assertAll(
                () -> assertThat(SchemaChanges.ran("select 1", database, () -> BEFORE)).isEmpty(),
                () -> assertThat(database).doesNotExist());
    }

    @Test
    void readsTheScriptButForCommentsAndRestarts() throws Exception {
        final RecordingDatabase database = new RecordingDatabase(Arrays.asList(new String[] {"-- 3 +/- SELECT"},
                new String[] {"CREATE SEQUENCE \"S\" START WITH 1 RESTART WITH 7"}));
        assertThat(SchemaChanges.scriptOf(database)).containsExactly("CREATE SEQUENCE \"S\" START WITH 1");
    }
}
