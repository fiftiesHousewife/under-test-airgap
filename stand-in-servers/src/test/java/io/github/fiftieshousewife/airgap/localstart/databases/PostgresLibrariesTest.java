package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Properties;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A fetched jar runs only if the loop was built with it, byte for byte; the build records every platform's jars.
class PostgresLibrariesTest {

    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern COORDINATES = Pattern.compile("[a-z0-9.]+:[a-z0-9-]+:[0-9.]+");
    private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private static File jar(final Path folder, final String name, final String text) throws IOException {
        return Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8)).toFile();
    }

    private static Properties checksums(final String name, final String sha256) {
        final Properties checksums = new Properties();
        checksums.setProperty(name, sha256);
        return checksums;
    }

    @Test
    void runsOnlyTheJarsItWasBuiltWith(@TempDir final Path folder) throws IOException {
        final File known = jar(folder, "known-1.0.jar", "abc");
        final File changed = jar(folder, "changed-1.0.jar", "abd");
        final File stranger = jar(folder, "stranger-1.0.jar", "abc");
        final Properties built = checksums("known-1.0.jar", ABC_SHA256);
        built.setProperty("changed-1.0.jar", ABC_SHA256);
        assertAll(
                () -> assertThat(PostgresLibraries.sha256(known)).isEqualTo(ABC_SHA256),
                () -> PostgresLibraries.check(Collections.singletonList(known), built),
                () -> assertThatThrownBy(() -> PostgresLibraries.check(Collections.singletonList(changed), built))
                        .isInstanceOf(IOException.class).hasMessageContaining("changed-1.0.jar")
                        .hasMessageContaining("SHA-256 differs"),
                () -> assertThatThrownBy(() -> PostgresLibraries.check(Collections.singletonList(stranger), built))
                        .isInstanceOf(IOException.class).hasMessageContaining("stranger-1.0.jar")
                        .hasMessageContaining("isn't a jar the loop was built with"),
                () -> assertThatThrownBy(() -> PostgresLibraries.check(Collections.singletonList(stranger)))
                        .isInstanceOf(IOException.class).hasMessageContaining("stranger-1.0.jar"));
    }

    @Test
    void theBuildRecordsEveryPlatformsBinariesZonkyAndTheLogger() throws IOException {
        final Properties recorded = new Properties();
        try (InputStream in = PostgresLibraries.class.getResourceAsStream(PostgresLibraries.CHECKSUMS)) {
            recorded.load(in);
        }
        assertThat(recorded.stringPropertyNames())
                .anyMatch(name -> name.startsWith("embedded-postgres-binaries-darwin-amd64-"))
                .anyMatch(name -> name.startsWith("embedded-postgres-binaries-darwin-arm64v8-"))
                .anyMatch(name -> name.startsWith("embedded-postgres-binaries-linux-amd64-"))
                .anyMatch(name -> name.startsWith("embedded-postgres-binaries-linux-arm64v8-"))
                .anyMatch(name -> name.startsWith("embedded-postgres-binaries-windows-amd64-"))
                .anyMatch(name -> name.startsWith("embedded-postgres-2."))
                .anyMatch(name -> name.startsWith("slf4j-simple-"))
                .allMatch(name -> SHA_256.matcher(recorded.getProperty(name)).matches());
    }

    @Test
    void fetchesZonkyTheBinariesForThisMachineAndALogger() throws IOException {
        assertAll(
                () -> assertThat(PostgresLibraries.platform("Mac OS X", "aarch64")).isEqualTo("darwin-arm64v8"),
                () -> assertThat(PostgresLibraries.platform("Mac OS X", "x86_64")).isEqualTo("darwin-amd64"),
                () -> assertThat(PostgresLibraries.platform("Linux", "amd64")).isEqualTo("linux-amd64"),
                () -> assertThat(PostgresLibraries.platform("Windows 11", "amd64")).isEqualTo("windows-amd64"),
                () -> assertThat(PostgresLibraries.coordinates("Linux", "aarch64"))
                        .allMatch(coordinates -> COORDINATES.matcher(coordinates).matches())
                        .anyMatch(coordinates -> coordinates.startsWith("io.zonky.test:embedded-postgres:"))
                        .anyMatch(coordinates -> coordinates.contains(":embedded-postgres-binaries-linux-arm64v8:"))
                        .anyMatch(coordinates -> coordinates.startsWith("org.slf4j:slf4j-simple:")));
    }
}
