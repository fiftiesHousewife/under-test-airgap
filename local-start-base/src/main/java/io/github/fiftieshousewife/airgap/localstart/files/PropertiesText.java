package io.github.fiftieshousewife.airgap.localstart.files;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A properties file's text, each setting below a comment saying why, escaped as a properties file needs, so a
 * backslash, a line break or a character outside ASCII in a setting can't change or add settings.
 */
public final class PropertiesText {

    private static final String CONTROL = "\\\n\r\t\f";
    private static final String CONTROL_LETTERS = "\\nrtf";
    private static final String SPECIAL_IN_KEYS = " =:#!";

    private PropertiesText() {
    }

    /**
     * @param heading the comment at the top
     * @param settings each setting's name, and its value and why, in the order they are written
     * @return the file's text
     */
    public static String of(final String heading, final Map<String, String[]> settings) {
        final StringBuilder text = new StringBuilder("# ").append(escaped(heading, "")).append('\n');
        for (final Map.Entry<String, String[]> setting : settings.entrySet()) {
            text.append("# ").append(escaped(setting.getValue()[1], "")).append('\n')
                    .append(escaped(setting.getKey(), SPECIAL_IN_KEYS)).append('=')
                    .append(value(setting.getValue()[0])).append('\n');
        }
        return text.toString();
    }

    // A value's leading space would otherwise be dropped.
    private static String value(final String value) {
        final String escaped = escaped(value, "");
        return escaped.startsWith(" ") ? "\\" + escaped : escaped;
    }

    // special: characters that need a backslash before them here, beyond the control characters
    private static String escaped(final String text, final String special) {
        return text.chars().mapToObj(c -> escaped((char) c, special)).collect(Collectors.joining());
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
