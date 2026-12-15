package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Arrays;
import java.util.Collections;
import java.util.regex.Pattern;

/**
 * Whether a failure says no row was found for a field: a sentence saying nothing was found, or that something doesn't
 * exist, that names the field, as "No user was found for this reset key" names {@code key}, or quotes the marker the
 * field was sent, as "Savings account with identifier agpsa6 does not exist" quotes {@code agpsa6}.
 */
public final class NoneFound {

    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");
    private static final Pattern NONE = Pattern.compile(
            "\\b(?:[Nn]o|[Nn]ot)\\b.*\\bfound\\b|\\b(?:does not|doesn't|did not|didn't) exist\\b");

    private NoneFound() {
    }

    /**
     * @param text the failure's text
     * @param field the field sent
     * @return whether a sentence of the text says nothing was found, and names the field
     */
    public static boolean isSaidOf(final String text, final String field) {
        return Arrays.stream(SENTENCE.split(text)).anyMatch(sentence -> NONE.matcher(sentence).find()
                && FailureText.named(sentence, Collections.singleton(field)).contains(field));
    }

    /**
     * @param text the failure's text
     * @param field the field sent the value
     * @param value the value sent
     * @return whether a sentence of the text says nothing was found by the field or by the value
     */
    public static boolean isSaidOf(final String text, final String field, final String value) {
        return isSaidOf(text, field) || isSaidOfValue(text, value);
    }

    /**
     * @param text the failure's text
     * @param value a unique value marker sent, which no other field was sent
     * @return whether a sentence of the text says nothing was found, and quotes the marker
     */
    public static boolean isSaidOfValue(final String text, final String value) {
        return value != null && !value.isEmpty() && Arrays.stream(SENTENCE.split(text))
                .anyMatch(sentence -> NONE.matcher(sentence).find() && sentence.contains(value));
    }
}
