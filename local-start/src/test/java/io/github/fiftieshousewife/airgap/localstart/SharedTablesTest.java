package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// Each kind of evidence about a field's value is read in one place, so a new wording, type or database is added once:
// a Java type's values in the types table (types/), a database's error codes in DatabaseErrors' table, and a field's
// path in FieldPaths. A file elsewhere that names a type, a code or an index of its own fails here
class SharedTablesTest {

    private static final List<String> MODULES = Arrays.asList("local-start-base", "api-document", "schema-inference",
            "stand-in-servers", "constraints", "explorer", "generated-tests", "local-start");
    private static final Pattern TYPE_NAMES = Pattern.compile(
            "\"L?java[./](?:time|math|util[./](?:UUID|Currency|Locale|TimeZone))[^\"]*\"");
    private static final Pattern ERROR_CODES = Pattern.compile("\\b(?:2200[1347]|2201[28]|22030|2350[2356]|23513)\\b");
    private static final Pattern INDEX_PATTERNS = Pattern.compile("\\\\\\\\\\[\\(?\\\\\\\\d");

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's modules, beside this one")
    private static List<String> holding(final Pattern pattern, final String owner) {
        return MODULES.stream().flatMap(module -> sources(Paths.get("..", module, "src/main/java")).stream())
                .filter(file -> file.toString().endsWith(".java") && !file.toString().contains(owner))
                .filter(file -> pattern.matcher(text(file)).find()).map(Path::toString)
                .collect(Collectors.toList());
    }

    private static List<Path> sources(final Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.collect(Collectors.toList());
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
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
    void namesAJavaTypeOnlyInTheTypesTable() {
        assertThat(holding(TYPE_NAMES, "/types/")).isEmpty();
    }

    @Test
    void holdsADatabasesErrorCodeOnlyInItsTable() {
        assertThat(holding(ERROR_CODES, "/record/DatabaseErrors")).isEmpty();
    }

    @Test
    void readsAFieldPathsIndexOnlyInFieldPaths() {
        assertThat(holding(INDEX_PATTERNS, "/FieldPaths")).isEmpty();
    }

    // The check reads the sources as written: FieldPaths' own pattern of an index is found by it
    @Test
    void findsAnIndexPatternWhereOneIsWritten() {
        assertThat(holding(INDEX_PATTERNS, "/no-owner/")).singleElement().asString().endsWith("FieldPaths.java");
    }
}
