package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The words of a mailed message's text that read as a code an application made: of letters and digits, holding a
// digit or written in capitals, as "Your login token is X7K2Q" holds X7K2Q. A code sent in the text, with no link,
// says nothing of the field it is for: the explorer offers it only to a field the code compares with a value it holds
final class MailedWords {

    private static final Pattern WORD = Pattern.compile("\\b[A-Za-z0-9]{4,64}\\b");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern LOWER = Pattern.compile("[a-z]");

    private MailedWords() {
    }

    static List<String> codesIn(final String message) {
        final String decoded = MailedLinks.decoded(message).replace("\r\n", "\n");
        final int body = decoded.indexOf("\n\n");
        final Matcher word = WORD.matcher(body < 0 ? decoded : decoded.substring(body));
        final Set<String> codes = new LinkedHashSet<>();
        while (word.find()) {
            if (DIGIT.matcher(word.group()).find() || !LOWER.matcher(word.group()).find()) {
                codes.add(word.group());
            }
        }
        return new ArrayList<>(codes);
    }
}
