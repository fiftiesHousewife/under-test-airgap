package io.github.fiftieshousewife.airgap.agent.text;

/**
 * Compares setting values, host names and paths without regard to case, for the letters A to Z only. Host names and
 * the agent's settings are plain ASCII, and folding case only there avoids the surprises of Unicode case rules.
 */
public final class Ascii {

    private static final int CASE_DISTANCE = 'a' - 'A';

    private Ascii() {
    }

    /** @return whether two texts are the same but for the case of A to Z */
    public static boolean equalsIgnoringCase(final String one, final String other) {
        if (one.length() != other.length()) {
            return false;
        }
        for (int i = 0; i < one.length(); i++) {
            if (lower(one.charAt(i)) != lower(other.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** @return whether a text ends with a suffix, but for the case of A to Z */
    public static boolean endsWithIgnoringCase(final String text, final String suffix) {
        return text.length() >= suffix.length()
                && equalsIgnoringCase(text.substring(text.length() - suffix.length()), suffix);
    }

    /** @return the text with A to Z in lower case */
    public static String lowerCase(final String text) {
        final char[] letters = text.toCharArray();
        for (int i = 0; i < letters.length; i++) {
            letters[i] = lower(letters[i]);
        }
        return new String(letters);
    }

    private static char lower(final char c) {
        return c >= 'A' && c <= 'Z' ? (char) (c + CASE_DISTANCE) : c;
    }
}
