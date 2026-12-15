package io.github.fiftieshousewife.airgap.agentapi;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import lombok.Builder;

// One shipped skill's folder in the project, and its marker, .airgap-skill: a line for the version, then a line for
// each file airgap wrote, its path and its SHA-256. The skill is written where the folder is missing, and replaced
// where every file still matches its line; a folder with no marker isn't airgap's, and is left.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, and paths from airgap's own jar")
@Builder
final class SkillFolder {

    private static final String VERSION = "version ";

    private final File folder;
    private final File compare;
    private final String version;

    // A console row for what was done, or null if the folder is as it should be, or isn't airgap's
    String written(final Map<String, byte[]> files) throws IOException {
        final File marker = new File(folder, ShippedSkills.MARKER);
        if (!folder.exists()) {
            write(folder, files);
            return "[+] wrote the " + folder.getName() + " skill into " + folder;
        }
        if (!marker.isFile()) {
            return null;
        }
        final Map<String, String> recorded = recorded(marker);
        return recorded.equals(hashes(files)) ? null : replaced(recorded, files);
    }

    // The skill replaced by the newer one, if the files airgap wrote are unchanged; else the newer one beside them
    private String replaced(final Map<String, String> recorded, final Map<String, byte[]> files) throws IOException {
        if (isUnchanged(recorded)) {
            for (final String path : recorded.keySet()) {
                Files.deleteIfExists(new File(folder, path).toPath());
            }
            write(folder, files);
            return "[+] updated the " + folder.getName() + " skill in " + folder + " to airgap " + version;
        }
        write(compare, files);
        return "[!] the " + folder.getName() + " skill in " + folder + " was changed, so it is left as it is; airgap "
                + version + "'s is in " + compare + " to compare";
    }

    private void write(final File into, final Map<String, byte[]> files) throws IOException {
        final StringBuilder marker = new StringBuilder(VERSION).append(version).append('\n');
        for (final Map.Entry<String, byte[]> file : files.entrySet()) {
            final File target = new File(into, file.getKey());
            Files.createDirectories(target.getAbsoluteFile().getParentFile().toPath());
            Files.write(target.toPath(), file.getValue());
            marker.append(file.getKey()).append(' ').append(sha256(file.getValue())).append('\n');
        }
        Files.write(new File(into, ShippedSkills.MARKER).toPath(), marker.toString().getBytes(StandardCharsets.UTF_8));
    }

    // Whether every file the marker names is there as airgap wrote it
    private boolean isUnchanged(final Map<String, String> recorded) throws IOException {
        for (final Map.Entry<String, String> file : recorded.entrySet()) {
            final File written = new File(folder, file.getKey());
            if (!written.isFile() || !sha256(Files.readAllBytes(written.toPath())).equals(file.getValue())) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> recorded(final File marker) throws IOException {
        final Map<String, String> recorded = new TreeMap<>();
        final List<String> lines = Files.readAllLines(marker.toPath(), StandardCharsets.UTF_8);
        for (final String line : lines) {
            final int space = line.lastIndexOf(' ');
            if (!line.startsWith(VERSION) && space > 0) {
                recorded.put(line.substring(0, space), line.substring(space + 1));
            }
        }
        return recorded;
    }

    private static Map<String, String> hashes(final Map<String, byte[]> files) {
        final Map<String, String> hashes = new TreeMap<>();
        files.forEach((path, bytes) -> hashes.put(path, sha256(bytes)));
        return hashes;
    }

    private static String sha256(final byte[] bytes) {
        try {
            final StringBuilder hex = new StringBuilder();
            for (final byte each : MessageDigest.getInstance("SHA-256").digest(bytes)) {
                hex.append(String.format(Locale.ROOT, "%02x", each));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("airgap: this Java has no SHA-256", missing);
        }
    }
}
