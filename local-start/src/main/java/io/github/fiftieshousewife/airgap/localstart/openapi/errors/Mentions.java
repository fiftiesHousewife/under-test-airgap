package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The fields a response's errors mention (see {@link ErrorEntries}'s formats), as {@code "productCode and quantity must
 * be present in each item of lines"} mentions {@code lines.productCode}: a field whose name, or the first part of a
 * nested one, is a whole word in the texts of an error that names a field, by name or in words, as {@code "Delivery
 * Date"} mentions {@code deliveryDate}; but an error naming a sent field names that field alone. An API may name a
 * field it wasn't sent, or a whole object, and say which field in its message. An error may also say the application
 * doesn't take a field, whether or not it was sent: that it isn't supported, recognised or allowed, or can't be
 * provided ({@link #NOT_TAKEN}).
 */
public final class Mentions {

    public static final Pattern NOT_TAKEN = Pattern.compile("(?<!value )(?:is )?not supported(?! value)"
            + "|(?<!value[ ._])unsupported(?! value)|unrecogni[sz]ed|not allowed"
            + "|cannot (also )?be provided|must not be (provided|present|sent)"
            + "|(?:supported|allowed|permitted) only (?:for|when|with)"
            + "|only (?:supported|allowed|permitted) (?:for|when|with)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern WORD_BREAK = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|[_-]");

    private Mentions() {
    }

    /**
     * @param sentence a sentence of an error
     * @return whether it says the field it is about isn't taken
     */
    public static boolean notTakenIn(final String sentence) {
        return NOT_TAKEN.matcher(sentence).find();
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held
     * @return those of them it mentions
     */
    public static Set<String> of(final String response, final Set<String> sent) {
        final Set<String> mentioned = new LinkedHashSet<>();
        ErrorEntries.of(response).stream().filter(entry -> !entry.getName().isEmpty()).forEach(entry -> mentioned
                .addAll(entry.among(sent).map(Collections::singleton).orElseGet(() -> wordsIn(entry.getTexts(),
                        sent))));
        return mentioned;
    }

    private static Set<String> wordsIn(final String texts, final Set<String> sent) {
        final String said = texts.toLowerCase(Locale.ROOT);
        return sent.stream().filter(name -> Pattern.compile("\\b" + inWords(name.split("\\.")[0]) + "\\b")
                .matcher(said).find()).collect(Collectors.toSet());
    }

    // A name as a pattern of its words, which a text may join or part with a space, an underscore or a hyphen:
    // deliveryDate matches deliveryDate, Delivery Date and delivery_date
    private static String inWords(final String name) {
        return Arrays.stream(WORD_BREAK.split(name)).map(word -> Pattern.quote(word
                .toLowerCase(Locale.ROOT))).collect(Collectors.joining("[\\s_-]?"));
    }
}
