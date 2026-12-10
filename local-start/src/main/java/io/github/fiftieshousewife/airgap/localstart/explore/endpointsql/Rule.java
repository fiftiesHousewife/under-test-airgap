package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

// How a value a parameter sent reached SQL: the ladder of rules, cheapest first, the first that explains a bound value
// kept with the link. A value encrypted with a key, or swapped for a code with no lookup in the record, matches none.
@SuppressFBWarnings(value = "IMPROPER_UNICODE",
        justification = "Values are compared ignoring case to recognise one, never to decide access")
enum Rule {
    EXACT {
        @Override
        boolean explains(final String sent, final String bound) {
            return sent.equals(bound);
        }
    },
    NUMERIC {
        @Override
        boolean explains(final String sent, final String bound) {
            final BigDecimal number = number(sent);
            return number != null && Optional.ofNullable(number(bound)).map(number::compareTo).orElse(1) == 0;
        }
    },
    CASE_AND_TRIMMING {
        @Override
        boolean explains(final String sent, final String bound) {
            return !sent.trim().isEmpty() && sent.trim().equalsIgnoreCase(bound.trim());
        }
    },
    DATE {
        @Override
        boolean explains(final String sent, final String bound) {
            return ISO_DAY.matcher(bound).lookingAt() && SentDates.of(sent).contains(bound.substring(0, DAY_LENGTH));
        }
    },
    WRAPPED_FOR_LIKE {
        @Override
        boolean explains(final String sent, final String bound) {
            final String unwrapped = WILDCARDS.matcher(bound).replaceAll("");
            return unwrapped.length() < bound.length() && unwrapped.equalsIgnoreCase(sent.trim());
        }
    },
    SPREAD_INTO_A_LIST {
        @Override
        boolean explains(final String sent, final String bound) {
            return sent.indexOf(',') >= 0 && Arrays.stream(sent.split(","))
                    .anyMatch(part -> EXACT.explains(part.trim(), bound) || NUMERIC.explains(part.trim(), bound));
        }
    },
    TRUE_OR_FALSE {
        @Override
        boolean explains(final String sent, final String bound) {
            final String upper = bound.toUpperCase(Locale.ROOT);
            return "true".equalsIgnoreCase(sent) && TRUE.contains(upper)
                    || "false".equalsIgnoreCase(sent) && FALSE.contains(upper);
        }
    },
    HASH {
        @Override
        boolean explains(final String sent, final String bound) {
            return Hashes.isHashOf(sent, bound);
        }
    };

    private static final Pattern ISO_DAY = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern WILDCARDS = Pattern.compile("^%++|%++$");
    private static final int DAY_LENGTH = 10;
    private static final int MOST_COMMON_LENGTH = 2;
    private static final Pattern LETTER = Pattern.compile("\\p{L}");
    private static final Set<String> TRUE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("Y", "1", "T",
            "YES", "TRUE")));
    private static final Set<String> FALSE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("N", "0", "F",
            "NO", "FALSE")));

    abstract boolean explains(String sent, String bound);

    // The parameters whose value explains the bound value by the best rule any of them matches: a unique value marker
    // by any rule; another value only exactly, and only one distinct enough not to be in many columns by chance
    static Map<String, Rule> explainingAny(final Map<String, String> sent, final String value) {
        final Map<String, Rule> matched = new TreeMap<>();
        sent.forEach((name, each) -> {
            if (UniqueValueMarkers.isMarker(each)) {
                explaining(each, value).ifPresent(rule -> matched.put(name, rule));
            } else if (isDistinct(each) && each.equals(value)) {
                matched.put(name, EXACT);
            }
        });
        final Optional<Rule> best = matched.values().stream().min(Comparator.naturalOrder());
        matched.values().removeIf(rule -> !rule.equals(best.orElse(rule)));
        return matched;
    }

    // The first rule that explains the bound value as the sent one, if any; an empty text explains nothing
    static Optional<Rule> explaining(final String sent, final String bound) {
        if (sent == null || bound == null || sent.isEmpty()) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(rule -> rule.explains(sent, bound)).findFirst();
    }

    // Text of three characters or more holding a letter, as a name or a code is: not a number, a date, true or false
    static boolean isDistinct(final String value) {
        return value != null && value.length() > MOST_COMMON_LENGTH && LETTER.matcher(value).find()
                && !isTrueOrFalse(value);
    }

    private static boolean isTrueOrFalse(final String value) {
        return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
    }

    // As the mapping writes it: lower case, in words
    String named() {
        return name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static BigDecimal number(final String text) {
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
