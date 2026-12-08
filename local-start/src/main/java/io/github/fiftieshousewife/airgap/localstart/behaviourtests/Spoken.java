package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import java.util.Locale;
import java.util.regex.Pattern;

// A test class's name as words, for its display name
final class Spoken {

    private static final Pattern CAMEL_CASE_BREAK = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private Spoken() {
    }

    // RetrieveAnAccountingClosure gives "retrieve an accounting closure"
    static String words(final String name) {
        return String.join(" ", CAMEL_CASE_BREAK.split(name)).toLowerCase(Locale.ROOT);
    }
}
