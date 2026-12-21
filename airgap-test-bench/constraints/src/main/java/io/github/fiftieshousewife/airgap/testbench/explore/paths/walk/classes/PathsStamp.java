package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;

/**
 * What a paths file was read from: a hash of the application's class files, of every class in path reading's module,
 * and of where ASM was loaded from, which holds its version. A paths file whose stamp differs from the one its reader
 * works out was read from other classes, or by another version of path reading, and is written again.
 */
public final class PathsStamp {

    private PathsStamp() {
    }

    /**
     * @param folderList the application's class folders, separated by white space
     * @return the stamp, as hexadecimal text
     * @throws IOException if a class file can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Reads the class folders the test bench names")
    public static String ofFolderList(final String folderList) throws IOException {
        final MessageDigest digest = sha256();
        final Map<String, Path> found = ClassFolders.found(Arrays.stream(folderList.trim().split("\\s+"))
                .map(Paths::get)
                .collect(Collectors.toList()));
        for (final Map.Entry<String, Path> c : new TreeMap<>(found).entrySet()) {
            digest.update(c.getKey().getBytes(StandardCharsets.UTF_8));
            digest.update(Files.readAllBytes(c.getValue()));
        }
        for (final Map.Entry<String, byte[]> c : pathReadingClasses().entrySet()) {
            digest.update(c.getKey().getBytes(StandardCharsets.UTF_8));
            digest.update(c.getValue());
        }
        digest.update(String.valueOf(home(ClassReader.class)).getBytes(StandardCharsets.UTF_8));
        return hex(digest.digest());
    }

    // The class files of path reading's module, by name, from the folder or the jar this class was loaded from
    private static Map<String, byte[]> pathReadingClasses() throws IOException {
        final Path home = home(PathsStamp.class);
        return Files.isDirectory(home) ? fromFolder(home) : fromJar(home);
    }

    private static Map<String, byte[]> fromFolder(final Path home) throws IOException {
        final Map<String, byte[]> found = new TreeMap<>();
        try (Stream<Path> all = Files.walk(home)) {
            for (final Path file : all.filter(f -> f.toString().endsWith(".class")).collect(Collectors.toList())) {
                found.put(home.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        }
        return found;
    }

    private static Map<String, byte[]> fromJar(final Path jar) throws IOException {
        final Map<String, byte[]> found = new TreeMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            final List<? extends ZipEntry> entries = zip.stream()
                    .filter(e -> e.getName().endsWith(".class"))
                    .collect(Collectors.toList());
            for (final ZipEntry e : entries) {
                try (InputStream in = zip.getInputStream(e)) {
                    found.put(e.getName(), readAll(in));
                }
            }
        }
        return found;
    }

    private static byte[] readAll(final InputStream in) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The folder or jar this class was loaded from, as the class loader reports it")
    private static Path home(final Class<?> type) throws IOException {
        final CodeSource source = type.getProtectionDomain().getCodeSource();
        if (source == null) {
            throw new IOException(String.format(Locale.ROOT, "The folder or jar %s was loaded from can't be found",
                    type.getName()));
        }
        try {
            return Paths.get(source.getLocation().toURI());
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new IOException(e);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(final byte[] bytes) {
        final StringBuilder text = new StringBuilder();
        for (final byte b : bytes) {
            text.append(String.format(Locale.ROOT, "%02x", b));
        }
        return text.toString();
    }
}
