package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;

/**
 * The class files in folders and jars, by each class's internal name, read in the order the file system lists them, the
 * first folder or jar holding a class giving it, as the JVM's class path does. A jar's own folders under META-INF,
 * which hold other versions of its classes, are left out. Each jar is opened once and kept open for its classes, opened
 * again where a build has written it since.
 */
public final class ClassFolders {

    private static final Map<String, FileSystem> JARS = new ConcurrentHashMap<>();

    private ClassFolders() {
    }

    /**
     * @param folders class folders and jars; one that doesn't exist holds none
     * @return each class's file, by the class's internal name
     * @throws IOException if a folder or a class file can't be read
     */
    public static Map<String, Path> found(final List<Path> folders) throws IOException {
        final Map<String, Path> found = new LinkedHashMap<>();
        for (final Path root : folders) {
            if (Files.isDirectory(root)) {
                addFolder(root, found);
            } else if (root.toString().endsWith(".jar") && Files.isRegularFile(root)) {
                addFolder(opened(root).getPath("/"), found);
            }
        }
        return found;
    }

    /** @return each class file's bytes, by the file's path under a folder, or none for a file not found */
    public static Function<String, Optional<byte[]>> bytes(final Map<String, Path> found) {
        return name -> read(found.get(name.substring(0, name.length() - ".class".length())));
    }

    // A jar, open for its classes to be read as they are asked for, until the JVM ends
    private static synchronized FileSystem opened(final Path jar) throws IOException {
        final String key = String.format(Locale.ROOT, "%s %d %d", jar.toAbsolutePath().normalize(), Files.size(jar),
                Files.getLastModifiedTime(jar).toMillis());
        FileSystem open = JARS.get(key);
        if (open == null) {
            open = FileSystems.newFileSystem(jar, (ClassLoader) null);
            JARS.put(key, open);
        }
        return open;
    }

    private static void addFolder(final Path root, final Map<String, Path> found) throws IOException {
        try (Stream<Path> all = Files.walk(root)) {
            for (final Path file : all.filter(x -> x.toString().endsWith(".class") && !x.startsWith("/META-INF"))
                    .collect(Collectors.toList())) {
                found.putIfAbsent(new ClassReader(Files.readAllBytes(file)).getClassName(), file);
            }
        }
    }

    private static Optional<byte[]> read(final Path file) {
        try {
            return file == null ? Optional.empty() : Optional.of(Files.readAllBytes(file));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
