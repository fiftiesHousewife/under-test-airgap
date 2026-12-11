package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a failure's text, its response and the exceptions its request met, points at: the fields whose markers it
// quotes, as a 400 quoting a value it can't read does, and the fields it mentions by name, as one listing a field
// that is missing or not supported does
final class FailureText {

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private FailureText() {
    }

    // The fields, of those named, whose names are words of the text
    static Set<String> mentioned(final String text, final Collection<String> names) {
        final Set<String> words = new HashSet<>();
        final Matcher word = WORD.matcher(text);
        while (word.find()) {
            words.add(word.group());
        }
        return names.stream().filter(words::contains).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The fields whose markers, by field, the text holds
    static Set<String> quoting(final String text, final Map<String, String> markers) {
        return markers.entrySet().stream().filter(marker -> text.contains(marker.getValue())).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
