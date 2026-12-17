package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

/**
 * What a 400 says a field it names must meet, beside a closed set (see {@link ListedValues}), as JSON Schema's
 * keywords: a bound, {@code minimum} 0 for {@code "must be greater than or equal to 0"} and {@code maximum} 9999 for
 * {@code "must not be greater than 9999"}, both for {@code "between 1 and 5"}, {@code exclusiveMinimum} 0 for
 * {@code "must be greater than 0"}, and {@code minLength} and {@code maxLength} for a count of characters; a regular
 * expression among the error's arguments, as {@code pattern}; another field the request sent, for {@code "is not
 * equal to password"}, as {@code sameAs}; and a field taken only in another case, to leave out.
 */
public final class MessageLimits {

    private static final Pattern NOT_EQUAL = Pattern.compile("is not equal to `?(\\w{1,80}(?:\\.\\w{1,80}){0,8})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ONLY_WHEN = Pattern.compile("\\b(?:(?:set|used|given|sent|provided|supported|allowed"
            + "|applicable)[ .]only|only be (?:set|used|given|sent|provided))[ .](?:when|if|for|with)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ANCHORED = Pattern.compile("^\\^.{2,500}|.{2,500}\\$$");
    private static final Pattern REGEX_SIGN = Pattern.compile("[\\[(?*+{|\\\\]");

    private MessageLimits() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return for each field sent an error names, its limits by keyword; none for a field no error limits
     */
    public static Map<String, Map<String, String>> of(final String response, final Map<String, String> sent) {
        final Map<String, Map<String, String>> limits = new LinkedHashMap<>();
        ErrorEntries.of(response).forEach(entry -> entry.among(sent.keySet()).ifPresent(name -> {
            final Map<String, String> found = limits.computeIfAbsent(name, ignored -> new LinkedHashMap<>());
            SaidBounds.of(entry.getTexts()).forEach(found::putIfAbsent);
            pattern(entry.getFields()).ifPresent(pattern -> found.put("pattern", pattern));
            other(entry.getTexts(), sent).filter(other -> !other.equals(name))
                    .ifPresent(other -> found.put("sameAs", other));
        }));
        limits.values().removeIf(Map::isEmpty);
        return limits;
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return each field sent an error says is taken only in some other case, a field to leave out, as {@code "can be
     *     set only when the type is not NONE"} or {@code "supported.only.for.semi.monthly.repayment.frequency"} does
     */
    public static Set<String> takenOnlyOtherwise(final String response, final Map<String, String> sent) {
        final Set<String> fields = new LinkedHashSet<>();
        ErrorEntries.of(response).stream()
                .filter(entry -> entry.says(ONLY_WHEN))
                .forEach(entry -> entry.among(sent.keySet()).ifPresent(fields::add));
        return fields;
    }

    // A regular expression among the error's arguments: one anchored at either end, with a sign only a regular
    // expression holds, that compiles
    private static Optional<String> pattern(final Map<?, ?> fields) {
        return fields.entrySet().stream()
                .filter(field -> String.valueOf(field.getKey()).startsWith("arg"))
                .flatMap(field -> texts(field.getValue()))
                .filter(text -> ANCHORED.matcher(text).matches() && REGEX_SIGN.matcher(text).find() && compiles(text))
                .findFirst();
    }

    private static Stream<String> texts(final Object value) {
        if (value instanceof Collection) {
            return ((Collection<?>) value).stream().flatMap(MessageLimits::texts);
        }
        if (value instanceof Map) {
            return texts(((Map<?, ?>) value).get("value"));
        }
        return value instanceof String ? Stream.of((String) value) : Stream.empty();
    }

    private static boolean compiles(final String text) {
        try {
            Pattern.compile(text);
            return true;
        } catch (PatternSyntaxException notARegularExpression) {
            return false;
        }
    }

    private static Optional<String> other(final String text, final Map<String, String> sent) {
        final Matcher said = NOT_EQUAL.matcher(text);
        if (!said.find()) {
            return Optional.empty();
        }
        final String named = said.group(1);
        return sent.keySet().stream()
                .filter(path -> path.equals(named) || path.endsWith("." + named))
                .findFirst();
    }
}
