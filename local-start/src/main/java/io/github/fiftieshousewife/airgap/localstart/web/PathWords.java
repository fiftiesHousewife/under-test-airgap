package io.github.fiftieshousewife.airgap.localstart.web;

/**
 * The words of an address's path as names: a resource's name in the singular.
 */
public final class PathWords {

    private PathWords() {
    }

    /**
     * @param word a path's word that names a resource, such as {@code clients} or {@code categories}
     * @return the word in the singular, such as {@code client} or {@code category}; the word itself if it doesn't end
     *     in s
     */
    public static String singular(final String word) {
        if (word.endsWith("ies")) {
            return word.substring(0, word.length() - 3) + "y";
        }
        return word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
    }
}
