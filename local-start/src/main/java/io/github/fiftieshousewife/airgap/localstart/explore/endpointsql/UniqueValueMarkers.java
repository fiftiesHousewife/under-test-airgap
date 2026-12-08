package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Values unique in a run, for the parameters nothing better is known for, so the endpoint-to-SQL mapping maps each
 * parameter to the column its value reaches with no other parameter's value alike. The kinds a parameter is given
 * follow its type, from the API document or the page's input, never its name: a whole number, a large prime; a date,
 * a day of its own, written as the parameter's example is if that is a date, else as ISO; an email address; text, a
 * short distinct pattern. A parameter of no known type is given each kind, a date first if its example is one. A
 * parameter keeps its markers for the run, so a correction can strike one off.
 */
public final class UniqueValueMarkers {

    private static final long FIRST_PRIME = 1_000_003L;
    private static final int FIRST_TEXT = 36 * 36 * 36;
    private static final int RADIX = 36;
    private static final LocalDate FIRST_DAY = LocalDate.of(2021, 2, 13);
    private static final Set<String> ISSUED = ConcurrentHashMap.newKeySet();
    private static final Map<String, List<Kind>> BY_TYPE = new HashMap<>();
    private static final List<Kind> ANY = Arrays.asList(Kind.TEXT, Kind.NUMBER, Kind.DATE, Kind.EMAIL);
    private static final List<Kind> DATE_FIRST = Arrays.asList(Kind.DATE, Kind.TEXT, Kind.NUMBER, Kind.EMAIL);

    static {
        Arrays.asList("boolean", "checkbox", "radio", "hidden").forEach(type -> BY_TYPE.put(type,
                Collections.emptyList()));
        Arrays.asList("integer", "number", "tel").forEach(type -> BY_TYPE.put(type, Arrays.asList(Kind.NUMBER)));
        BY_TYPE.put("date", Arrays.asList(Kind.DATE));
        BY_TYPE.put("email", Arrays.asList(Kind.EMAIL));
        BY_TYPE.put("password", Arrays.asList(Kind.TEXT));
    }

    private final Map<String, List<String>> fields = new HashMap<>();
    private long lastPrime = FIRST_PRIME - 2;
    private int texts;
    private int days;

    private enum Kind { TEXT, NUMBER, DATE, EMAIL }

    /**
     * @param parameter the parameter, named so no other endpoint's parameter of the same name shares it
     * @param type its type as the API document or the page's input gives it, or empty
     * @param example the value the document or the page gives it, or empty
     * @return its markers, in the order to try them; none for true or false, a choice or a hidden input
     */
    public List<String> forField(final String parameter, final String type, final String example) {
        return fields.computeIfAbsent(parameter, name -> made(type, example));
    }

    /** @param value a value sent @return whether a run's markers made it, so it is safe to show */
    public static boolean isMarker(final String value) {
        return ISSUED.contains(value);
    }

    private List<String> made(final String type, final String example) {
        final Optional<DateTimeFormatter> format = SentDates.formatOf(example);
        final List<Kind> kinds = BY_TYPE.getOrDefault(type, format.isPresent() ? DATE_FIRST : ANY);
        return kinds.stream().map(kind -> marker(kind, format.orElse(DateTimeFormatter.ISO_LOCAL_DATE)))
                .collect(Collectors.toList());
    }

    private String marker(final Kind kind, final DateTimeFormatter format) {
        final String marker;
        if (kind == Kind.NUMBER) {
            marker = nextPrime();
        } else if (kind == Kind.DATE) {
            marker = format.format(FIRST_DAY.plusDays(days++));
        } else {
            final String text = "ag" + Integer.toString(FIRST_TEXT + texts++, RADIX);
            marker = kind == Kind.EMAIL ? text + "@example.invalid" : text;
        }
        ISSUED.add(marker);
        return marker;
    }

    private String nextPrime() {
        do {
            lastPrime += 2;
        } while (!isPrime(lastPrime));
        return Long.toString(lastPrime);
    }

    private static boolean isPrime(final long number) {
        for (long divisor = 3; divisor * divisor <= number; divisor += 2) {
            if (number % divisor == 0) {
                return false;
            }
        }
        return true;
    }
}
