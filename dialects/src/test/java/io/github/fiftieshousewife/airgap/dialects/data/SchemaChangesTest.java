package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// What makes one schema from another: a table gone is dropped, one changed dropped and made again with what names it,
// and anything new made, in the script's order
class SchemaChangesTest {

    private static final String CLIENTS = "CREATE MEMORY TABLE \"PUBLIC\".\"CLIENTS\"(\"ID\" INTEGER)";
    private static final String NOTES = "CREATE MEMORY TABLE \"PUBLIC\".\"NOTES\"(\"ID\" INTEGER)";
    private static final String NOTES_KEY = "ALTER TABLE \"PUBLIC\".\"NOTES\" ADD CONSTRAINT \"PK\""
            + " PRIMARY KEY(\"ID\")";

    @Test
    void makesTheSchemaAfterFromTheOneBefore() {
        final String wider = "CREATE MEMORY TABLE \"PUBLIC\".\"NOTES\"(\"ID\" INTEGER, \"BODY\" VARCHAR(9))";
        assertAll(
                () -> assertThat(SchemaChanges.made(Collections.singletonList(CLIENTS),
                        Arrays.asList(CLIENTS, NOTES, NOTES_KEY))).containsExactly(NOTES, NOTES_KEY),
                () -> assertThat(SchemaChanges.made(Arrays.asList(CLIENTS, NOTES), Collections.singletonList(CLIENTS)))
                        .containsExactly("DROP TABLE IF EXISTS \"PUBLIC\".\"NOTES\" CASCADE"),
                () -> assertThat(SchemaChanges.made(Arrays.asList(NOTES, NOTES_KEY), Arrays.asList(wider, NOTES_KEY)))
                        .containsExactly("DROP TABLE IF EXISTS \"PUBLIC\".\"NOTES\" CASCADE", wider, NOTES_KEY),
                () -> assertThat(SchemaChanges.changes("  Alter table x add y int")).isTrue(),
                () -> assertThat(SchemaChanges.changes("select 'create'")).isFalse());
    }
}
