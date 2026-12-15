package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.words.NameWords;
import io.github.fiftieshousewife.airgap.standins.mail.MailedCodes;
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

    private static final Pattern ANY_WORD = Pattern.compile("[A-Za-z0-9]+");
    private static final int SHORTEST_PART = 3;

    private MailedWords() {
    }

    static List<String> codesIn(final String message) {
        return MailedCodes.in(message);
    }

    // Whether the message's text holds a word of the name, a part of three letters or more of it, in any case
    static boolean names(final String message, final String name) {
        final Set<String> words = new LinkedHashSet<>();
        final Matcher word = ANY_WORD.matcher(MailedCodes.body(message).toLowerCase(Locale.ROOT));
        while (word.find()) {
            words.add(word.group());
        }
        return NameWords.of(name).stream().filter(part -> part.length() >= SHORTEST_PART)
                .anyMatch(part -> words.contains(part.toLowerCase(Locale.ROOT)));
    }
}
