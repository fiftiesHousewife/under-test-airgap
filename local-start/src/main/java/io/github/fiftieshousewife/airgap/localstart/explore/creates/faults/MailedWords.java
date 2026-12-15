package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The words of a mailed message's text that read as a code an application made: of letters and digits, holding a
// digit or written in capitals, as "Your login token is X7K2Q" holds X7K2Q. A code sent in the text, with no link,
// says nothing of the field it is for: the explorer offers it only to a field the code compares with a value it holds,
// whose name the text names, as "token" names otpToken, so a field such as a locale compared with a list is not sent it
final class MailedWords {

    private static final Pattern WORD = Pattern.compile("\\b[A-Za-z0-9]{4,64}\\b");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern NAME_PARTS = Pattern.compile(
            "(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|[^A-Za-z0-9]+");
    private static final Pattern ANY_WORD = Pattern.compile("[A-Za-z0-9]+");
    private static final int SHORTEST_PART = 3;

    private MailedWords() {
    }

    static List<String> codesIn(final String message) {
        final Matcher word = WORD.matcher(text(message));
        final Set<String> codes = new LinkedHashSet<>();
        while (word.find()) {
            if (DIGIT.matcher(word.group()).find() || !LOWER.matcher(word.group()).find()) {
                codes.add(word.group());
            }
        }
        return new ArrayList<>(codes);
    }

    // Whether the message's text holds a word of the name, a part of three letters or more of it, in any case
    static boolean names(final String message, final String name) {
        final Set<String> words = new LinkedHashSet<>();
        final Matcher word = ANY_WORD.matcher(text(message).toLowerCase(Locale.ROOT));
        while (word.find()) {
            words.add(word.group());
        }
        return Arrays.stream(NAME_PARTS.split(name)).filter(part -> part.length() >= SHORTEST_PART)
                .anyMatch(part -> words.contains(part.toLowerCase(Locale.ROOT)));
    }

    // The message's body, after its headers, decoded
    private static String text(final String message) {
        final String decoded = MailedLinks.decoded(message).replace("\r\n", "\n");
        final int body = decoded.indexOf("\n\n");
        return body < 0 ? decoded : decoded.substring(body);
    }
}
