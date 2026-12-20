package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;

/** The class files in folders, by each class's internal name, read in the order the file system lists them. */
public final class ClassFolders {

    private ClassFolders() {
    }

    /**
     * @param folders class folders; one that doesn't exist holds none
     * @return each class's file, by the class's internal name
     * @throws IOException if a folder or a class file can't be read
     */
    public static Map<String, Path> found(final List<Path> folders) throws IOException {
        final Map<String, Path> found = new LinkedHashMap<>();
        for (final Path root : folders) {
            if (Files.isDirectory(root)) {
                addFolder(root, found);
            }
        }
        return found;
    }

    /** @return each class file's bytes, by the file's path under a folder, or none for a file not found */
    public static Function<String, Optional<byte[]>> bytes(final Map<String, Path> found) {
        return name -> read(found.get(name.substring(0, name.length() - ".class".length())));
    }

    private static void addFolder(final Path root, final Map<String, Path> found) throws IOException {
        try (Stream<Path> all = Files.walk(root)) {
            for (final Path file : all.filter(x -> x.toString().endsWith(".class")).collect(Collectors.toList())) {
                found.put(new ClassReader(Files.readAllBytes(file)).getClassName(), file);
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
