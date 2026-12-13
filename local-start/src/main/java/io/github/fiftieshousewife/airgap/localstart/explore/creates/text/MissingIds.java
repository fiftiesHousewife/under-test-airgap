package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The fields whose value a failure names as the identifier of a row that doesn't exist, as "Code value with
 * identifier 10 does not exist" names the 10 a field sent, though it was the document's example and not a marker.
 */
public final class MissingIds {

    private static final Pattern MISSING = Pattern.compile(
            "\\b(?:identifier|id)\\s+'?([A-Za-z0-9_-]+)'?[^.]*?\\b(?:does not exist|not found|is not found)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern WORDS = Pattern.compile("[^a-z]+");

    private MissingIds() {
    }

    /**
     * @param text the failure's text
     * @param markers the markers the try sent, by field
     * @param sent the values the try sent, by field
     * @return the fields whose markers the text quotes (see FailureText#quoting), and each field whose value it names
     *     as a missing row's identifier
     */
    public static Set<String> orQuoted(final String text, final Map<String, String> markers,
            final Map<String, String> sent) {
        final Set<String> found = new LinkedHashSet<>(FailureText.quoting(text, markers));
        final Matcher missing = MISSING.matcher(text);
        while (missing.find()) {
            final String id = missing.group(1);
            final List<String> holding = sent.entrySet().stream().filter(each -> id.equals(each.getValue()))
                    .map(Map.Entry::getKey).collect(Collectors.toList());
            found.addAll(holding.size() == 1 ? holding : namedBy(wordsBefore(text, missing.start()), holding));
        }
        return found;
    }

    // Of several fields holding the id, the one whose name holds a word the row's kind is named by, as "Fixed deposit
    // product with identifier 1" names productId and not feeInterval; none if no one field does
    private static List<String> namedBy(final List<String> words, final List<String> holding) {
        final List<String> named = holding.stream().filter(field -> words.stream().anyMatch(word -> lastPart(field)
                .toLowerCase(Locale.ROOT).contains(word))).collect(Collectors.toList());
        return named.size() == 1 ? named : Collections.emptyList();
    }

    // The words of the row's kind, before "with identifier", lower case, of three letters or more
    private static List<String> wordsBefore(final String text, final int at) {
        final String before = text.substring(Math.max(0, text.lastIndexOf('.', at - 1) + 1), at);
        return Arrays.stream(WORDS.split(before.toLowerCase(Locale.ROOT))).filter(word -> word.length() > 2
                && !"with".equals(word)).collect(Collectors.toList());
    }

    private static String lastPart(final String field) {
        return field.substring(field.lastIndexOf('.') + 1);
    }
}
