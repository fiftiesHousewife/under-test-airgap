package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.regex.Pattern;

/**
 * The words of an error saying the application doesn't take a field, whether or not it was sent: that it isn't
 * supported, recognised or allowed, or can't be provided.
 */
public final class NotTaken {

    public static final Pattern PATTERN = Pattern.compile("(?<!value )(?:is )?not supported(?! value)"
            + "|(?<!value[ ._])unsupported(?! value)|unrecogni[sz]ed|not allowed"
            + "|cannot (also )?be provided|must not be (provided|present|sent)"
            + "|(?:supported|allowed|permitted) only (?:for|when|with)"
            + "|only (?:supported|allowed|permitted) (?:for|when|with)",
            Pattern.CASE_INSENSITIVE);

    private NotTaken() {
    }

    /**
     * @param sentence a sentence of an error
     * @return whether it says the field it is about isn't taken
     */
    public static boolean saidIn(final String sentence) {
        return PATTERN.matcher(sentence).find();
    }
}
