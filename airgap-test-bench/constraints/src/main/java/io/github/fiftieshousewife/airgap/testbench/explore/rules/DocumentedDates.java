package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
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
// sent. A locale is an ISO language's code, and for each date the nearest pair of fields under which it parses is the
// one kept, of those in its own object or one around it
final class DocumentedDates {

    private static final Pattern DATE_PATTERN = Pattern.compile("(?=.*y)(?=.*M)(?=.*d)[yuMLdEG ./,'-]{6,30}");
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}(?:[_-][A-Z]{2})?");
    private static final Pattern SPELLED = Pattern.compile("MMM|LLL|E");
    private static final Set<String> LANGUAGES = new HashSet<>(Arrays.asList(Locale.getISOLanguages()));

    private DocumentedDates() {
    }

    static List<Rule> of(final Map<String, String> examples, final Rule about) {
        final List<List<String>> pairs = pairs(examples);
        final List<Rule> rules = new ArrayList<>();
        examples.forEach((path, example) -> pairs.stream()
                .filter(pair -> encloses(pair, path) && example != null
                        && parses(example, examples.get(pair.get(0)), examples.get(pair.get(1))))
                .max(Comparator.comparingInt(DocumentedDates::depth))
                .ifPresent(pair -> rules.addAll(under(pair, about.toBuilder().fieldPath(path).build(), example))));
        return rules;
    }

    // How deep the pair's pattern sits: the nearest pair around a date is the deepest
    private static int depth(final List<String> pair) {
        return pair.get(0).length() - pair.get(0).replace(".", "").length();
    }

    // Whether the pattern and the locale are in the date's own object or one around it: a date in one list item isn't
    // read with the pattern another list holds
    private static boolean encloses(final List<String> pair, final String date) {
        return pair.stream().allMatch(field -> date.startsWith(field.substring(0, field.lastIndexOf('.') + 1)));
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

    // The rules on a date that parses with the pair's pattern and locale, the rule it is read for holding its path
    private static List<Rule> under(final List<String> pair, final Rule date, final String example) {
        return Arrays.asList(date.toBuilder().kind(RuleKind.PARSED_WITH).clearValues().values(pair).build(),
                date.toBuilder().kind(RuleKind.EXAMPLES).clearValues().value(example).build(),
                neededBeside(date, pair.get(0), date.getFieldPath().getText()),
                neededBeside(date, pair.get(1), date.getFieldPath().getText()));
    }

    static Optional<Boolean> parses(final Rule rule, final String value, final RequestValues sent) {
        final String pattern = sent.valueOf(FieldPath.of(rule.getValues().get(0))).orElse(null);
        final String locale = rule.getValues().size() > 1
                ? sent.valueOf(FieldPath.of(rule.getValues().get(1))).orElse(null) : null;
        return pattern == null || locale == null ? Optional.empty() : Optional.of(parses(value, pattern, locale));
    }

    private static Rule neededBeside(final Rule about, final String needed, final String date) {
        return about.toBuilder()
                .fieldPath(needed)
                .kind(RuleKind.REQUIRED)
                .clearValues()
                .onlyWhen(Condition.sent(date))
                .build();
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
