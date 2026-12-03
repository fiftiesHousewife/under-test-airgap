package io.github.fiftieshousewife.airgap.localstart;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The local profile the loop writes before each start, application-local.properties, in a folder the start is told
 * to read settings from: each stand-in setting, sorted, below a comment naming the system it stands in for. It is
 * under the build's own folder, so the agent reads it as something the build made, and the checkout stays clean.
 * Keys, values and comments are escaped as a properties file needs, so a backslash, a line break or a character
 * outside ASCII in a setting can't change or add settings.
 */
public final class ProfileFile {

    private static final String CONTROL = "\\\n\r\t\f";
    private static final String CONTROL_LETTERS = "\\nrtf";
    private static final String SPECIAL_IN_KEYS = " =:#!";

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
        final StringBuilder text = new StringBuilder(
                "# Written by the airgap local-start loop: each setting stands in for a system the application"
                        + " reached.\n");
        for (final Map.Entry<String, StandIn> setting : new TreeMap<>(settings).entrySet()) {
            text.append("# ").append(escaped(setting.getValue().getWhy(), "")).append('\n')
                    .append(escaped(setting.getKey(), SPECIAL_IN_KEYS)).append('=')
                    .append(value(setting.getValue().getValue())).append('\n');
        }
        Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.ISO_8859_1));
    }

    // A value's leading space would otherwise be dropped.
    private static String value(final String value) {
        final String escaped = escaped(value, "");
        return escaped.startsWith(" ") ? "\\" + escaped : escaped;
    }

    // special: characters that need a backslash before them here, beyond the control characters
    static String escaped(final String text, final String special) {
        final StringBuilder out = new StringBuilder();
        for (final char c : text.toCharArray()) {
            out.append(escaped(c, special));
        }
        return out.toString();
    }

    private static String escaped(final char c, final String special) {
        final int control = CONTROL.indexOf(c);
        if (control >= 0) {
            return "\\" + CONTROL_LETTERS.charAt(control);
        }
        if (special.indexOf(c) >= 0) {
            return "\\" + c;
        }
        return c < ' ' || c > '~' ? String.format(Locale.ROOT, "\\u%04x", (int) c) : String.valueOf(c);
    }
}
