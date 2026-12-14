package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The values each parameter of a link in a mailed message is given, by the parameter's name, as an activation mail's
// .../activate?key=Xq81 gives key the value Xq81: the link says which field the value is for. A message sent
// quoted-printable, as mail with HTML often is, is read decoded, and an HTML link's &amp; as &.
final class MailedLinks {

    private static final Pattern PARAMETER = Pattern.compile("[?&]([A-Za-z_][A-Za-z0-9_]*)=([^&\\s\"'<>#]+)");
    private static final Pattern SOFT_BREAK = Pattern.compile("=\r?\n");
    private static final Pattern ESCAPED = Pattern.compile("=([0-9A-F]{2})");

    private MailedLinks() {
    }

    static Map<String, List<String>> of(final String message) {
        final Map<String, List<String>> given = new LinkedHashMap<>();
        final Matcher parameter = PARAMETER.matcher(decoded(message).replace("&amp;", "&"));
        while (parameter.find()) {
            given.computeIfAbsent(parameter.group(1), ignored -> new ArrayList<>()).add(unescaped(parameter.group(2)));
        }
        return given;
    }

    private static String decoded(final String message) {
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

    private static String unescaped(final String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException | IllegalArgumentException unreadable) {
            return value;
        }
    }
}
