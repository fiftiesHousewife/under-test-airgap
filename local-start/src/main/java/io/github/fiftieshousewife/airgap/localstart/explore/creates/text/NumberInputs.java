package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The fields the application's code failed to read as a number, whatever type the API document gives them: each whose
 * value sent a {@code NumberFormatException}'s message quotes, as the JDK writes it, {@code For input string:
 * "ag57yc"}, or Jackson's does, {@code from String "ag57yc": not a valid `java.lang.Long` value}; and each a sentence
 * of a failure names first and says is not a valid number, as "The parameter `transferAmount` has value: ag55q6 which
 * is invalid decimal value" does. Such a field is sent {@link #PLAIN} next: 1, where ids, codes and an enum's numbers
 * most often start.
 */
public final class NumberInputs {

    public static final String PLAIN = "1";
    private static final Pattern INPUT = Pattern.compile("For input string: \"([^\"]*)\""
            + "|from String \"([^\"]*)\": not a valid `java\\.(?:lang\\.(?:Long|Integer|Short|Byte|Double|Float)"
            + "|math\\.Big(?:Decimal|Integer))` value");
    private static final Pattern NOT_A_NUMBER = Pattern.compile(
            "\\b(?:invalid|not an?|not a valid)\\s+(?:decimal|integer|whole|long|numeric|number)\\b"
                    + "|\\bmust be a number\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SENTENCE = Pattern.compile("[!?\\n]+|\\.(?:\\s|$)");

    private NumberInputs() {
    }

    /**
     * @param text a failure's text
     * @param names the create's fields
     * @return the fields its sentences say are not valid numbers
     */
    public static Set<String> named(final String text, final Collection<String> names) {
        return SENTENCE.splitAsStream(text).filter(sentence -> NOT_A_NUMBER.matcher(sentence).find())
                .flatMap(sentence -> FailureText.firstNamed(sentence, names).stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * @param thrown the messages of the exceptions a try met, none if it met none
     * @param sent the values the try sent, by field
     * @return the fields whose values the messages quote as numbers that failed to parse
     */
    public static Set<String> in(final String thrown, final Map<String, String> sent) {
        final Set<String> quoted = new HashSet<>();
        final Matcher input = INPUT.matcher(thrown == null ? "" : thrown);
        while (input.find()) {
            quoted.add(input.group(1) == null ? input.group(2) : input.group(1));
        }
        return sent.entrySet().stream().filter(each -> quoted.contains(each.getValue())).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
