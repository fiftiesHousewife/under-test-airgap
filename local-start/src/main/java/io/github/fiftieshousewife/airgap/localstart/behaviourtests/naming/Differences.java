package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.TextMarkers;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a behaviour sent that tells it apart from the class's first success, in words: each value that differs from
// that request's, or, for the first, nothing; a value only in a display name, a method's name keeping the field alone.
// Never a field sent a text marker the explorer made up, which says nothing to a reader; nor one the path names, or
// sent a value the path holds, as the row's id is: "by id" already says the request names a row
final class Differences {

    private static final Pattern IN_PATH = Pattern.compile("\\{([^}/]+)}");
    private static final Pattern PLAIN = Pattern.compile("-?[0-9][0-9.:-]*");
    private static final int MOST = 3;
    private static final int LONGEST_VALUE = 30;

    private final Map<String, String> sent;
    private final boolean showingValues;
    private final Set<String> inPath = new HashSet<>();

    // showingValues: each value in the words, for a display name; else only its field, for a method's name
    Differences(final Map<?, ?> behaviour, final boolean showingValues) {
        this.sent = Values.textMap(behaviour, "values");
        this.showingValues = showingValues;
        final Matcher named = IN_PATH.matcher(Values.text(behaviour, "address", ""));
        while (named.find()) {
            inPath.add(named.group(1));
        }
    }

    // reference: the values of the class's first success
    String from(final Optional<Map<String, String>> reference) {
        final List<String> differing = sent.keySet().stream().filter(this::tellsApart)
                .filter(name -> reference
                .map(values -> !Objects.equals(sent.get(name), values.get(name))).orElse(false))
                .limit(MOST).map(this::phrase).collect(Collectors.toList());
        return differing.isEmpty() ? "" : " with " + joined(differing);
    }

    // Whether the field's value would say something to a reader: not a marker, nor the path's
    private boolean tellsApart(final String name) {
        final String value = sent.get(name);
        return !TextMarkers.hasTheForm(value) && !inPath.contains(name)
                && inPath.stream().noneMatch(each -> value.equals(sent.get(each)));
    }

    private String phrase(final String name) {
        final String value = sent.get(name);
        if (value.isEmpty()) {
            return "an empty " + Words.spoken(name);
        }
        return Words.spoken(name) + (showingValues ? " " + shown(value) : "");
    }

    // A number or a date as it is; other text quoted, and cut if long
    private static String shown(final String value) {
        if (PLAIN.matcher(value).matches()) {
            return value;
        }
        return "\"" + (value.length() > LONGEST_VALUE ? value.substring(0, LONGEST_VALUE) + "..." : value) + "\"";
    }

    private static String joined(final List<String> phrases) {
        final int last = phrases.size() - 1;
        return last == 0 ? phrases.get(0)
                : String.join(", ", phrases.subList(0, last)) + " and " + phrases.get(last);
    }
}
