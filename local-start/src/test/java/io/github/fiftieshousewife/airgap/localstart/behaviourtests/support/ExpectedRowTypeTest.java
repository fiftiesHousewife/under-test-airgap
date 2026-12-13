package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.tools.ToolProvider;
import org.hamcrest.Matcher;
import org.hamcrest.StringDescription;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The generated ExpectedRow and WrittenRow, compiled: an expected row matches a row the stand-in read that holds each
// column it names, by value or by matcher, and says which column didn't match; each prints as a test's code does
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Compiling and loading the generated source throws what the compiler and reflection throw")
class ExpectedRowTypeTest {

    private static final String PACKAGE = "org.example.behaviours";
    private static final Matcher<String> CANCELLED = equalTo("cancelled");

    private static ClassLoader compiled(final Path folder) throws Exception {
        final String written = write(folder, WrittenRowType.of(ClassName.get(PACKAGE, WrittenRowType.NAME)));
        final String expected = write(folder, ExpectedRowType.of(ClassName.get(PACKAGE, ExpectedRowType.NAME)));
        ToolProvider.getSystemJavaCompiler().run(null, null, null, "-cp", System.getProperty("java.class.path"),
                "-d", folder.toString(), written, expected);
        return new URLClassLoader(new URL[] {folder.toUri().toURL()}, ExpectedRowTypeTest.class.getClassLoader());
    }

    private static String write(final Path folder, final TypeSpec type) throws IOException {
        final File source = folder.resolve(PACKAGE.replace('.', '/')).resolve(type.name + ".java").toFile();
        Files.createDirectories(source.getParentFile().toPath());
        Files.write(source.toPath(), JavaFile.builder(PACKAGE, type).build().toString()
                .getBytes(StandardCharsets.UTF_8));
        return source.getPath();
    }

    private static Object row(final ClassLoader loader, final String... parts) throws Exception {
        final Method of = loader.loadClass(PACKAGE + ".WrittenRow").getMethod("of", String[].class);
        return of.invoke(null, (Object) parts);
    }

    @SuppressWarnings("unchecked")
    private static Matcher<Object> expected(final ClassLoader loader, final String change, final Object... columns)
            throws Exception {
        final Class<?> type = loader.loadClass(PACKAGE + ".ExpectedRow");
        final Constructor<?> made = type.getConstructor(String.class, String.class);
        Object expected = made.newInstance("orders", change);
        for (int at = 0; at < columns.length; at += 2) {
            expected = type.getMethod("column", String.class, Matcher.class).invoke(expected, columns[at],
                    columns[at + 1]);
        }
        return (Matcher<Object>) expected;
    }

    private static String mismatch(final Matcher<Object> matcher, final Object row) {
        final StringDescription description = new StringDescription();
        matcher.describeMismatch(row, description);
        return description.toString();
    }

    @Test
    void matchesARowHoldingEachColumnItNamesByValueOrMatcherAndSaysWhichDoesnt(@TempDir final Path folder)
            throws Exception {
        final ClassLoader loader = compiled(folder);
        final Object read = row(loader, "orders", "updated", "id", "7", "status", "cancelled", "note", null);
        final Matcher<Object> byValue = expected(loader, "updated", "status", CANCELLED);
        final Matcher<Object> byMatcher = expected(loader, "updated", "id", notNullValue(), "note", nullValue());
        final Matcher<Object> otherValue = expected(loader, "updated", "status", equalTo("open"));
        assertAll(
                () -> assertThat(byValue.matches(read)).isTrue(),
                () -> assertThat(byMatcher.matches(read)).isTrue(),
                () -> assertThat(otherValue.matches(read)).isFalse(),
                () -> assertThat(expected(loader, "deleted", "status", CANCELLED).matches(read)).isFalse(),
                () -> assertThat(expected(loader, "updated", "total", CANCELLED).matches(read)).isFalse(),
                () -> assertThat(mismatch(otherValue, read)).isEqualTo("column status was \"cancelled\""),
                () -> assertThat(byValue.toString()).isEqualTo(String.format(Locale.ROOT, "rowUpdatedIn(\"orders\")%n"
                        + "        .column(\"status\", \"cancelled\")")),
                () -> assertThat(read).hasToString(String.format(Locale.ROOT, "rowUpdatedIn(\"orders\")%n"
                        + "        .column(\"id\", equalTo(\"7\"))%n"
                        + "        .column(\"status\", equalTo(\"cancelled\"))%n"
                        + "        .column(\"note\", nullValue())")));
    }

    // A value holding quotes, such as JSON, prints escaped, as the test's code would hold it
    @Test
    void printsAWrittenValueWithItsQuotesEscaped(@TempDir final Path folder) throws Exception {
        final Object read = row(compiled(folder), "orders", "inserted", "flags", "{\"active\":true}");
        assertThat(read).hasToString(String.format(Locale.ROOT, "rowInsertedIn(\"orders\")%n"
                + "        .column(\"flags\", equalTo(\"{\\\"active\\\":true}\"))"));
    }
}
