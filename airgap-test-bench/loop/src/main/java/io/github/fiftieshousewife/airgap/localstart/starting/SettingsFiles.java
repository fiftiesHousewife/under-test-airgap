package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The project's settings files, as they were before the first launch, put back before each launch after it: a page the
 * explorer used may have saved a setting, such as the application's language, which would last into the next launch.
 */
public final class SettingsFiles {

    private static final Set<String> KINDS = new HashSet<>(Arrays.asList("xml", "properties", "json", "yaml", "yml",
            "conf", "cfg", "ini", "toml"));
    private static final Set<String> PASSED_OVER = new HashSet<>(Arrays.asList("build", "target", ".git", ".gradle",
            ".idea", "node_modules", "testing"));
    private static final int DEEPEST = 8;
    private static final long MOST_BYTES = 1 << 20;

    private final Path directory;
    private final Map<Path, byte[]> before = new LinkedHashMap<>();

    private SettingsFiles(final File directory) {
        this.directory = directory.toPath();
    }

    /**
     * @param inner what to do before each launch
     * @param directory the folder the application is launched in; null for none
     * @return that, after the settings files are put back as they were before the first launch
     */
    public static Exerciser putBackBefore(final Exerciser inner, final File directory) {
        if (directory == null) {
            return inner;
        }
        final SettingsFiles files = new SettingsFiles(directory);
        return () -> {
            files.putBackOrKeep();
            inner.run();
        };
    }

    private void putBackOrKeep() throws IOException {
        if (before.isEmpty()) {
            keep();
        } else {
            putBack();
        }
    }

    private void keep() throws IOException {
        for (final Path file : settingsFiles()) {
            before.put(file, Files.readAllBytes(file));
        }
    }

    private void putBack() throws IOException {
        for (final Map.Entry<Path, byte[]> kept : before.entrySet()) {
            if (!Arrays.equals(kept.getValue(), Files.isRegularFile(kept.getKey())
                    ? Files.readAllBytes(kept.getKey()) : null)) {
                Files.write(kept.getKey(), kept.getValue());
            }
        }
    }

    private List<Path> settingsFiles() throws IOException {
        if (!Files.isDirectory(directory)) {
            return Collections.emptyList();
        }
        try (Stream<Path> files = Files.walk(directory, DEEPEST)) {
            return files.filter(this::isSettings).collect(Collectors.toList());
        }
    }

    private boolean isSettings(final Path file) {
        final String name = file.toFile().getName();
        final String kind = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return KINDS.contains(kind) && Files.isRegularFile(file) && file.toFile().length() <= MOST_BYTES
                && isOutsidePassedOver(file);
    }

    private boolean isOutsidePassedOver(final Path file) {
        for (final Path part : directory.relativize(file)) {
            if (PASSED_OVER.contains(part.toString())) {
                return false;
            }
        }
        return true;
    }
}
