package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The application's main class, among the module's compiled classes: the one annotated @SpringBootApplication, or
// else the only class with a main method. Read from the class files' text, without loading them.
final class MainClasses {

    private static final String SPRING_BOOT_APPLICATION =
            "Lorg/springframework/boot/autoconfigure/SpringBootApplication;";
    private static final String MAIN_DESCRIPTOR = "([Ljava/lang/String;)V";

    private MainClasses() {
    }

    // Returns the main class's name, or null if there is none, or several
    static String find(final File classes) throws IOException {
        if (!classes.isDirectory()) {
            return null;
        }
        final List<Path> mains = new ArrayList<>();
        final List<Path> springBoot = new ArrayList<>();
        for (final Path file : classFiles(classes.toPath())) {
            sort(file, mains, springBoot);
        }
        final List<Path> chosen = springBoot.isEmpty() ? mains : springBoot;
        return chosen.size() == 1 ? name(classes.toPath(), chosen.get(0)) : null;
    }

    // A class with a main method goes on the first list, and also on the second if it's a Spring Boot application.
    private static void sort(final Path file, final List<Path> mains, final List<Path> springBoot) throws IOException {
        final String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
        if (text.contains(MAIN_DESCRIPTOR) && text.contains("main")) {
            mains.add(file);
            if (text.contains(SPRING_BOOT_APPLICATION)) {
                springBoot.add(file);
            }
        }
    }

    private static List<Path> classFiles(final Path classes) throws IOException {
        try (Stream<Path> files = Files.walk(classes)) {
            return files.filter(file -> file.toString().endsWith(".class") && !file.toString().contains("$"))
                    .sorted().collect(Collectors.toList());
        }
    }

    private static String name(final Path classes, final Path file) {
        final String relative = classes.relativize(file).toString();
        return relative.substring(0, relative.length() - ".class".length()).replace(File.separatorChar, '.');
    }
}
