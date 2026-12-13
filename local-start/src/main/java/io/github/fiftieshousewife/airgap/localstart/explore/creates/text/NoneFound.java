package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Arrays;
import java.util.Collections;
import java.util.regex.Pattern;

/**
 * Whether a failure says no row was found for a field: a sentence saying nothing was found, or that something doesn't
 * exist, that names the field, as "No user was found for this reset key" names {@code key}.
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
}
