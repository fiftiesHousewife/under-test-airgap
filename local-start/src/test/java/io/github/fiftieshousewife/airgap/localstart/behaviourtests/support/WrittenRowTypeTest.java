package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The generated WrittenRow, compiled and compared with AssertJ: a row the stand-in read equals an expected one that
// names some of its columns with the same values, and prints as a test's code does
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Compiling and loading the generated source throws what the compiler and reflection throw")
class WrittenRowTypeTest {

    private static final String PACKAGE = "org.example.behaviours";

    private static Method of(final Path folder) throws Exception {
        final File source = folder.resolve(PACKAGE.replace('.', '/')).resolve("WrittenRow.java").toFile();
        Files.createDirectories(source.getParentFile().toPath());
        Files.write(source.toPath(), JavaFile.builder(PACKAGE, WrittenRowType.of(ClassName.get(PACKAGE,
                WrittenRowType.NAME))).build().toString().getBytes(StandardCharsets.UTF_8));
        ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", folder.toString(), source.getPath());
        final URLClassLoader loader = new URLClassLoader(new URL[] {folder.toUri().toURL()},
                WrittenRowTypeTest.class.getClassLoader());
        return loader.loadClass(PACKAGE + ".WrittenRow").getMethod("of", String[].class);
    }

    private static Object row(final Method of, final String... parts) throws Exception {
        return of.invoke(null, (Object) parts);
    }

    @Test
    void equalsARowThatHoldsEveryColumnItNamesAndPrintsAsATestsCode(@TempDir final Path folder) throws Exception {
        final Method of = of(folder);
        final Object read = row(of, "shop/orders", "updated", "id", "7", "status", "cancelled");
        final Object expected = row(of, "shop/orders", "updated", "status", "cancelled");
        final Object otherValue = row(of, "shop/orders", "updated", "status", "open");
        final Object otherColumn = row(of, "shop/orders", "updated", "id", "7", "note", "late");
        assertAll(
                () -> assertThat(Arrays.asList(read)).containsExactlyInAnyOrder(expected),
                () -> assertThat(read).isNotEqualTo(otherValue).isNotEqualTo(otherColumn)
                        .isNotEqualTo(row(of, "shop/orders", "deleted", "status", "cancelled")),
                () -> assertThat(read).hasSameHashCodeAs(expected),
                () -> assertThat(expected).hasToString(String.format("updated(\"shop/orders\")%n"
                        + "        .with(\"status\", \"cancelled\")")));
    }
}
