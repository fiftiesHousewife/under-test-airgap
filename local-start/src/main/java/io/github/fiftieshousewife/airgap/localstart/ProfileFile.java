package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.files.PropertiesText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * The local profile the loop writes before each start, application-local.properties, in a folder the start is told
 * to read settings from: each stand-in setting, sorted, below a comment naming the system it stands in for. It is
 * under the build's own folder, so the agent reads it as something the build made, and the checkout stays clean.
 * Its text is a {@link PropertiesText}.
 */
public final class ProfileFile {

    private ProfileFile() {
    }

    /**
     * @param folder the loop's folder
     * @return the argument that gives a Spring application the local profile the loop writes in its folder
     */
    public static String argument(final File folder) {
        return "--spring.config.additional-location=file:" + folder.getAbsolutePath() + File.separator;
    }

    static void write(final File file, final Map<String, StandIn> settings) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        final Map<String, String[]> sorted = new LinkedHashMap<>();
        new TreeMap<>(settings).forEach((name, standIn) -> sorted.put(name,
                new String[] {standIn.getValue(), standIn.getWhy()}));
        Files.write(file.toPath(), PropertiesText.of("Written by the airgap local-start loop: each setting stands in"
                + " for a system the application reached.", sorted).getBytes(StandardCharsets.ISO_8859_1));
    }
}
