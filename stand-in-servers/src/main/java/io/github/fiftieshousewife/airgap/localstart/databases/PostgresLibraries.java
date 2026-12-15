package io.github.fiftieshousewife.airgap.localstart.databases;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

// What the Postgres stand-in runs on: Zonky's embedded Postgres, without the binaries it names for other machines,
// the Postgres binaries for this one, as Zonky names its platforms, and SLF4J's simple logger, so what Postgres says
// when it fails to start is in the server's log. The versions are the build's, written into
// airgap-postgres.properties when the loop is built, and the SHA-256 of every jar they fetch, on every platform, into
// airgap-postgres-sha256.properties, so a jar the build's repositories changed or replaced is never run.
final class PostgresLibraries {

    static final String BINARIES_GROUP = "io.zonky.test.postgres";
    static final String CHECKSUMS = "airgap-postgres-sha256.properties";
    private static final int BUFFER = 64 * 1024;

    private PostgresLibraries() {
    }

    // The coordinates of Zonky's library, the binaries for the machine named, and the logger
    static List<String> coordinates(final String osName, final String osArch) throws IOException {
        final Properties versions = properties("airgap-postgres.properties");
        return Arrays.asList(versions.getProperty("library"),
                versions.getProperty("binaries").replace("{platform}", platform(osName, osArch)),
                versions.getProperty("logger"));
    }

    // H2's coordinates, for the dialect stand-ins
    static String h2() throws IOException {
        return properties("airgap-postgres.properties").getProperty("h2");
    }

    // Zonky's name for the machine: darwin, windows or linux, then amd64 or arm64v8
    static String platform(final String osName, final String osArch) {
        final String os = osName.toLowerCase(Locale.ROOT);
        final String system = os.contains("mac") ? "darwin" : os.contains("win") ? "windows" : "linux";
        final String arch = osArch.toLowerCase(Locale.ROOT);
        return system + "-" + (arch.contains("aarch64") || arch.contains("arm64") ? "arm64v8" : "amd64");
    }

    // Throws, naming the jar, if any fetched jar isn't one the loop was built with, byte for byte
    static void check(final List<File> fetched) throws IOException {
        check(fetched, properties(CHECKSUMS));
    }

    static void check(final List<File> fetched, final Properties checksums) throws IOException {
        for (final File jar : fetched) {
            checkOne(jar, checksums.getProperty(jar.getName()));
        }
    }

    private static void checkOne(final File jar, final String expected) throws IOException {
        if (expected == null) {
            throw new IOException(jar + " isn't a jar the loop was built with, so it isn't run");
        }
        if (!expected.equals(sha256(jar))) {
            throw new IOException(jar + " isn't the jar the loop was built with: its SHA-256 differs, so it isn't run");
        }
    }

    static String sha256(final File jar) throws IOException {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException missing) {
            throw new IOException("this JVM has no SHA-256", missing);
        }
        try (InputStream in = Files.newInputStream(jar.toPath())) {
            final byte[] buffer = new byte[BUFFER];
            for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
        }
        final StringBuilder hex = new StringBuilder();
        for (final byte each : digest.digest()) {
            hex.append(String.format(Locale.ROOT, "%02x", each));
        }
        return hex.toString();
    }

    private static Properties properties(final String name) throws IOException {
        final Properties read = new Properties();
        try (InputStream in = PostgresLibraries.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException(name + " is missing from the loop's own jar");
            }
            read.load(in);
        }
        return read;
    }
}
