package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What a CHECK constraint on one column holds, read from its clause as the database's catalog writes it: the values an
 * {@code IN} list allows, as {@code "STATUS" IN('ACTIVE', 'CLOSED')}, and the bounds a comparison with a number or a
 * {@code BETWEEN} sets, as {@code "AMOUNT" > 0}. A clause of another form, such as a pattern or a negation, holds none.
 */
public final class CheckClauses {

    private static final Pattern NEGATED = Pattern.compile("(?i)\\bNOT\\b|<>|!=");
    private static final Pattern IN_LIST = Pattern.compile("(?i)\\bIN\\s*\\(([^)]{1,2000})\\)");
    private static final Pattern BETWEEN = Pattern.compile(
            "(?i)\\bBETWEEN\\s+(-?\\d{1,18}(?:\\.\\d{1,18})?)\\s+AND\\s+(-?\\d{1,18}(?:\\.\\d{1,18})?)");
    private static final Pattern COMPARED = Pattern.compile(
            "\"?\\w+\"?\\s*(>=|<=|>|<)\\s*(-?\\d{1,18}(?:\\.\\d{1,18})?)");
    private static final Pattern QUOTES = Pattern.compile("^'|'$");
    private static final Map<String, String> LIMITS = new HashMap<>();

    static {
        LIMITS.put(">=", "minimum");
        LIMITS.put(">", "exclusiveMinimum");
        LIMITS.put("<=", "maximum");
        LIMITS.put("<", "exclusiveMaximum");
    }

    private CheckClauses() {
    }

    /**
     * @param clause the clause, or null for a column with none
     * @return what it holds, if it holds a list of values or a bound
     */
    public static Optional<Declared> of(final String clause) {
        if (clause == null || NEGATED.matcher(clause).find()) {
            return Optional.empty();
        }
        final List<String> allowed = listed(clause);
        final Map<String, String> limits = bounds(clause);
        return allowed.isEmpty() && limits.isEmpty() ? Optional.empty()
                : Optional.of(new Declared(false, limits, allowed));
    }

    private static List<String> listed(final String clause) {
        final Matcher list = IN_LIST.matcher(clause);
        return list.find() ? Arrays.stream(list.group(1).split(",")).map(String::trim)
                .map(item -> QUOTES.matcher(item).replaceAll("").replace("''", "'")).collect(Collectors.toList())
                : Collections.emptyList();
    }

    private static Map<String, String> bounds(final String clause) {
        final Map<String, String> limits = new HashMap<>();
        final Matcher between = BETWEEN.matcher(clause);
        if (between.find()) {
            limits.put("minimum", between.group(1));
            limits.put("maximum", between.group(2));
        }
        final Matcher compared = COMPARED.matcher(clause);
        while (compared.find()) {
            limits.put(LIMITS.get(compared.group(1)), compared.group(2));
        }
        return limits;
    }
}
