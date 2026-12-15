package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// Each kind of evidence about a field's value is read in one place, so a new wording, type or database is added once:
// a Java type's values in the types table (types/), a database's error codes in DatabaseErrors' table, and a field's
// path in FieldPaths. A file elsewhere that names a type, a code or an index of its own fails here
class SharedTablesTest {

    private static final Path SOURCES = Paths.get("src/main/java/io/github/fiftieshousewife/airgap/localstart");
    private static final Pattern TYPE_NAMES = Pattern.compile(
            "\"L?java[./](?:time|math|util[./](?:UUID|Currency|Locale|TimeZone))[^\"]*\"");
    private static final Pattern ERROR_CODES = Pattern.compile("\\b(?:2200[1347]|2201[28]|22030|2350[2356]|23513)\\b");
    private static final Pattern INDEX_PATTERNS = Pattern.compile("\\\\\\\\\\[\\(?\\\\\\\\d");

    private static List<String> holding(final Pattern pattern, final String owner) throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            return files.filter(file -> file.toString().endsWith(".java") && !file.toString().contains(owner))
                    .filter(file -> pattern.matcher(text(file)).find()).map(Path::toString)
                    .collect(Collectors.toList());
        }
    }

    private static String text(final Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }

    @Test
    void namesAJavaTypeOnlyInTheTypesTable() throws IOException {
        assertThat(holding(TYPE_NAMES, "/types/")).isEmpty();
    }

    @Test
    void holdsADatabasesErrorCodeOnlyInItsTable() throws IOException {
        assertThat(holding(ERROR_CODES, "/record/DatabaseErrors")).isEmpty();
    }

    @Test
    void readsAFieldPathsIndexOnlyInFieldPaths() throws IOException {
        assertThat(holding(INDEX_PATTERNS, "/FieldPaths")).isEmpty();
    }

    // The check reads the sources as written: FieldPaths' own pattern of an index is found by it
    @Test
    void findsAnIndexPatternWhereOneIsWritten() throws IOException {
        assertThat(holding(INDEX_PATTERNS, "/no-owner/")).singleElement().asString().endsWith("FieldPaths.java");
    }
}
