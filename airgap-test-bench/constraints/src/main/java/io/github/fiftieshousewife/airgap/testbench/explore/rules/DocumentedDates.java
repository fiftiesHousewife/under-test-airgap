package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// A date read with the pattern and the locale two other fields hold, as the API document's examples show them: one
// field's example a date pattern, such as {@code dd MMMM yyyy}, another's a locale, such as {@code en}, and a third's a
// date written in that pattern, as {@code 17 December 2026}. The date must parse with them ({@code parsedWith}, its
// values the pattern's field and the locale's), its example is a value to try, and the two are needed while the date is
// sent. A locale is an ISO language's code, and the first pair of fields under which a date parses is the one kept
final class DocumentedDates {

    static final String KEYWORD = "parsedWith";
    private static final Pattern DATE_PATTERN = Pattern.compile("(?=.*y)(?=.*M)(?=.*d)[yuMLdEG ./,'-]{6,30}");
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}(?:[_-][A-Z]{2})?");
    private static final Pattern SPELLED = Pattern.compile("MMM|LLL|E");
    private static final Set<String> LANGUAGES = new HashSet<>(Arrays.asList(Locale.getISOLanguages()));

    private DocumentedDates() {
    }

    static List<Rule> of(final Map<String, String> examples, final Rule about) {
        return pairs(examples).stream()
                .map(pair -> under(pair, examples, about))
                .filter(rules -> !rules.isEmpty())
                .findFirst()
                .orElse(Collections.emptyList());
    }

    // Each pattern field beside each locale field, a pattern spelled in letters first: only then does the locale a
    // date parses in show the locale field is one
    private static List<List<String>> pairs(final Map<String, String> examples) {
        final List<String> locales = fieldsMatching(examples, LOCALE).stream()
                .filter(field -> LANGUAGES.contains(examples.get(field).split("[_-]")[0]))
                .collect(Collectors.toList());
        return fieldsMatching(examples, DATE_PATTERN).stream()
                .sorted(Comparator.comparing(field -> !SPELLED.matcher(examples.get(field)).find()))
                .flatMap(pattern -> locales.stream().map(locale -> Arrays.asList(pattern, locale)))
                .collect(Collectors.toList());
    }

    // The rules on each field whose example parses with the pair's pattern and locale; none if no example does
    private static List<Rule> under(final List<String> pair, final Map<String, String> examples, final Rule about) {
        final List<Rule> rules = new ArrayList<>();
        examples.forEach((path, example) -> {
            if (example != null && parses(example, examples.get(pair.get(0)), examples.get(pair.get(1)))) {
                rules.add(about.toBuilder().path(path).keyword(KEYWORD).clearValues().values(pair).build());
                rules.add(about.toBuilder().path(path).keyword("examples").clearValues().value(example).build());
                rules.add(neededBeside(about, pair.get(0), path));
                rules.add(neededBeside(about, pair.get(1), path));
            }
        });
        return rules;
    }

    static Optional<Boolean> parses(final Rule rule, final String value, final Map<String, String> body) {
        final String pattern = body.get(rule.getValues().get(0));
        final String locale = rule.getValues().size() > 1 ? body.get(rule.getValues().get(1)) : null;
        return pattern == null || locale == null ? Optional.empty() : Optional.of(parses(value, pattern, locale));
    }

    private static Rule neededBeside(final Rule about, final String needed, final String date) {
        return about.toBuilder().path(needed).keyword("required").clearValues().when(Condition.sent(date)).build();
    }

    private static List<String> fieldsMatching(final Map<String, String> examples, final Pattern shape) {
        return examples.entrySet().stream()
                .filter(field -> field.getValue() != null && shape.matcher(field.getValue()).matches())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private static boolean parses(final String date, final String pattern, final String locale) {
        try {
            DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(locale.replace('_', '-'))).parse(date);
            return true;
        } catch (DateTimeParseException | IllegalArgumentException unreadable) {
            return false;
        }
    }
}
