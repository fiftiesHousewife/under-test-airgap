package io.github.fiftieshousewife.airgap.localstart.explore.enums;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The fields whose value an application passed to an enum's {@code valueOf}, which threw: the JDK's message is "No enum
 * constant", the enum's canonical name, a dot and the name it was given. Read from what the application logged during
 * a request, since a server error's body seldom holds it. An application may change a value before it looks it up,
 * such as to upper case, so a value is matched ignoring case; a value two fields sent is taken as each one's.
 */
public final class EnumRejections {

    private static final Pattern MESSAGE = Pattern.compile("No enum constant (\\S+?)]?(?:\\s|$)");

    private EnumRejections() {
    }

    /**
     * @param logged the lines the application logged during the request
     * @param sent the value of each field the request sent
     * @return the canonical name of the enum each field's value was looked up in, by field
     */
    public static Map<String, String> of(final String logged, final Map<String, String> sent) {
        final Map<String, String> enums = new LinkedHashMap<>();
        final Matcher found = MESSAGE.matcher(logged);
        while (found.find()) {
            final String constant = found.group(1);
            sent.forEach((field, value) -> {
                final String name = "." + value.toUpperCase(Locale.ROOT);
                if (!value.isEmpty() && constant.toUpperCase(Locale.ROOT).endsWith(name)) {
                    enums.putIfAbsent(field, constant.substring(0, constant.length() - name.length()));
                }
            });
        }
        return enums;
    }
}
