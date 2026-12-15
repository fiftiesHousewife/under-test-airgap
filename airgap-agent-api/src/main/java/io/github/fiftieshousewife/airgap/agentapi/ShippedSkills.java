package io.github.fiftieshousewife.airgap.agentapi;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The AI assistant skills airgap ships, which each build tool's plugin writes into the build's root on each run: into
 * {@code .claude/skills/<skill>/}, which Claude Code reads, and {@code .github/skills/<skill>/}, which GitHub Copilot
 * reads. A skill is written where it is missing, and replaced where the files airgap wrote are unchanged; one a person
 * changed is left, with the newer one written beside the build's output to compare. A folder airgap didn't write is
 * left alone. {@code skills: false} in the build's settings file turns this off. {@code MARKER} is the file beside
 * each skill that holds airgap's version and the SHA-256 of each file it wrote.
 */
public final class ShippedSkills {

    public static final String MARKER = ".airgap-skill";
    private static final List<String> FOLDERS = Arrays.asList(".claude/skills", ".github/skills");
    private static final String RESOURCES = "/io/github/fiftieshousewife/airgap/agentapi/skills/";
    private static final Pattern TURNED_OFF = Pattern.compile("(?m)^skills:\\s*false\\s*(#.*)?$");

    private ShippedSkills() {
    }

    /**
     * @param root the build's root
     * @param compare where a newer skill is written when a person changed the project's copy, as
     *     {@code build/airgap/skills}
     * @return a console row for each skill written, replaced or left because a person changed it
     * @throws IOException if a skill can't be read from the jar, or written
     */
    public static List<String> written(final File root, final File compare) throws IOException {
        if (isTurnedOff(root)) {
            return new ArrayList<>();
        }
        final Map<String, Map<String, byte[]>> skills = bundled();
        final String version = new String(read("version.txt"), StandardCharsets.UTF_8).trim();
        final List<String> rows = new ArrayList<>();
        for (final String folder : FOLDERS) {
            for (final Map.Entry<String, Map<String, byte[]>> skill : skills.entrySet()) {
                final String path = folder + "/" + skill.getKey();
                rows.add(SkillFolder.builder().folder(new File(root, path)).compare(new File(compare, path))
                        .version(version).build().written(skill.getValue()));
            }
        }
        rows.removeIf(Objects::isNull);
        return rows;
    }

    private static boolean isTurnedOff(final File root) throws IOException {
        final File settings = SettingsFiles.nearest(root, root);
        return settings != null && TURNED_OFF.matcher(new String(Files.readAllBytes(settings.toPath()),
                StandardCharsets.UTF_8)).find();
    }

    // Each skill's files, by their path in the skill's folder, read from the list the build wrote into the jar
    private static Map<String, Map<String, byte[]>> bundled() throws IOException {
        final Map<String, Map<String, byte[]>> skills = new TreeMap<>();
        for (final String path : new String(read("files.txt"), StandardCharsets.UTF_8).split("\n")) {
            if (!path.isEmpty()) {
                final int slash = path.indexOf('/');
                skills.computeIfAbsent(path.substring(0, slash), ignoredName -> new LinkedHashMap<>())
                        .put(path.substring(slash + 1), read(path));
            }
        }
        return skills;
    }

    private static byte[] read(final String path) throws IOException {
        try (InputStream in = ShippedSkills.class.getResourceAsStream(RESOURCES + path)) {
            if (in == null) {
                throw new IOException("airgap: the jar has no shipped skill file " + path);
            }
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                bytes.write(buffer, 0, read);
            }
            return bytes.toByteArray();
        }
    }
}
