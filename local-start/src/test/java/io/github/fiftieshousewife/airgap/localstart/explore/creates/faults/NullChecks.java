package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

// An application's validator: one value it parses as a date, whose null the JDK names by its own parameter; one it
// checks itself by the field's name; and one it reads through a helper holding the field's name and hands to a JDK
// method whose parameter has the same name, as a formatter given the body's locale is
final class NullChecks {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss", Locale.ROOT);

    private NullChecks() {
    }

    static LocalDateTime startOf(final Map<String, String> body) {
        return LocalDateTime.parse(body.get("startDateTime"), FORMAT);
    }

    static String localeOf(final Map<String, String> body) {
        return Objects.requireNonNull(body.get("locale"), "locale");
    }

    static DateTimeFormatter formatterOf(final Map<String, String> body) {
        final Locale locale = tagged(body);
        return FORMAT.withLocale(locale);
    }

    private static Locale tagged(final Map<String, String> body) {
        final String tag = body.get("locale");
        return tag == null ? null : Locale.forLanguageTag(tag);
    }
}
