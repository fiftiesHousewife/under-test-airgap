package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseNamesTest {

    @TempDir
    Path classes;

    @Test
    void takesTheDatabaseTheDataNamesIfOpenElseTheOneTheNamesFileMapsItTo() throws IOException {
        final Path file = classes.resolve(DatabaseNames.FILE);
        Files.createDirectories(classes.resolve("airgap/data"));
        Files.write(file, "orders=orders-db\n".getBytes(StandardCharsets.UTF_8));
        final Thread thread = Thread.currentThread();
        final ClassLoader before = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()}, null)) {
            thread.setContextClassLoader(loader);
            final List<String> started = List.of("orders-db", "audit");
            assertAll(
                    () -> assertThat(DatabaseNames.startedAs("orders", started)).isEqualTo("orders-db"),
                    () -> assertThat(DatabaseNames.startedAs("audit", started)).isEqualTo("audit"),
                    () -> assertThat(DatabaseNames.startedAs("other", started)).isEqualTo("other"));
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    @Test
    void putsTheOneDatabaseStartedBeforeATableAlone() {
        assertAll(
                () -> assertThat(DatabaseNames.withDatabase("label", List.of("bank"))).isEqualTo("bank/label"),
                () -> assertThat(DatabaseNames.withDatabase("shop/label", List.of("bank"))).isEqualTo("shop/label"),
                () -> assertThatThrownBy(() -> DatabaseNames.withDatabase("label", List.of("bank", "audit")))
                        .hasMessageContaining("[bank, audit]"));
    }
}
