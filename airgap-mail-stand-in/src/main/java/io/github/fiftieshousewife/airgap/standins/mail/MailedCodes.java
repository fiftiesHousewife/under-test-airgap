package io.github.fiftieshousewife.airgap.standins.mail;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words of a mailed message's text that read as a code an application made: of letters and digits, holding a
 * digit or written in capitals, as "Your login token is X7K2Q" holds X7K2Q. A message sent quoted-printable, as mail
 * with HTML often is, is read decoded.
 */
public final class MailedCodes {

    private static final Pattern WORD = Pattern.compile("\\b[A-Za-z0-9]{4,64}\\b");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern SOFT_BREAK = Pattern.compile("=\r?\n");
    private static final Pattern ESCAPED = Pattern.compile("=([0-9A-F]{2})");

    private MailedCodes() {
    }

    /**
     * @param message the message as sent, headers first
     * @return each code in its body, in the order they come, once each
     */
    public static List<String> in(final String message) {
        final Matcher word = WORD.matcher(body(message));
        final Set<String> codes = new LinkedHashSet<>();
        while (word.find()) {
            if (DIGIT.matcher(word.group()).find() || !LOWER.matcher(word.group()).find()) {
                codes.add(word.group());
            }
        }
        return new ArrayList<>(codes);
    }

    /**
     * @param message the message as sent, headers first
     * @return its body, after its headers, decoded
     */
    public static String body(final String message) {
        final String decoded = decoded(message).replace("\r\n", "\n");
        final int body = decoded.indexOf("\n\n");
        return body < 0 ? decoded : decoded.substring(body);
    }

    /**
     * @param message the message as sent
     * @return the message, decoded if it was sent quoted-printable
     */
    public static String decoded(final String message) {
        if (!message.toLowerCase(Locale.ROOT).contains("quoted-printable")) {
            return message;
        }
        final Matcher escaped = ESCAPED.matcher(SOFT_BREAK.matcher(message).replaceAll(""));
        final StringBuffer text = new StringBuffer();
        while (escaped.find()) {
            escaped.appendReplacement(text, Matcher.quoteReplacement(String.valueOf(
                    (char) Integer.parseInt(escaped.group(1), 16))));
        }
        return escaped.appendTail(text).toString();
    }
}
