package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.fiftieshousewife.airgap.localstart.files.TestFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The tests' data: a table's versions joined, and each change to a schema copied as it is
class DataFilesTest {

    @Test
    void joinsATablesVersionsAndCopiesTheSchemasChanges(@TempDir final Path folder) throws IOException {
        TestFiles.write(folder.resolve("calls-data/bank/notes/1.csv"), "\"AIRGAP_ROW\",\"id\"\n\"1\",\"5\"\n");
        TestFiles.write(folder.resolve("calls-data/bank/notes/2.csv"), "\"AIRGAP_ROW\",\"id\"\n\"2\",\"6\"\n");
        TestFiles.write(folder.resolve("calls-data/bank/~schema/1.sql"), "CREATE TABLE notes");
        final Map<?, ?> behaviour = Collections.singletonMap("data", Arrays.asList("bank/notes@2", "bank/~schema@1"));
        final List<Map<?, ?>> kept = Collections.singletonList(behaviour);
        assertThat(DataFiles.of(folder.toFile(), Collections.singletonList(kept), Collections.emptyList()))
                .containsOnly(entry(DataFiles.FOLDER + "bank/notes.csv",
                        "\"AIRGAP_ROW\",\"id\"\n\"1\",\"5\"\n\"2\",\"6\"\n"),
                        entry(DataFiles.FOLDER + "bank/~schema/1.sql", "CREATE TABLE notes"));
    }

    @Test
    void takesAStateWithOnlyANextIdOrLeftOutColumnsAsATableMetEmpty() {
        assertThat(Arrays.asList("db/a@", "db/b@#4", "db/c@#4;id", "db/d@;id", "db/e@1-3#4", "db/f@2"))
                .filteredOn(DataFiles::holdsRows).containsExactly("db/e@1-3#4", "db/f@2");
    }
}
