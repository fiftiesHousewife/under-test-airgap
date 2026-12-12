package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.zip.CRC32;

/**
 * Values unique in a run, for the parameters nothing better is known for, so the endpoint-to-SQL mapping maps each
 * parameter to the column its value reaches with no other parameter's value alike. The kinds a parameter is given
 * follow its type, from the API document or the page's input, never its name: a whole number, a large prime; a date,
 * a day of its own, written as the parameter's example is if that is a date, else as ISO, at midnight for a date and
 * time; a UUID, one made from the marker's number; an email address; text, a
 * short distinct pattern. A parameter of no known type is given each kind, a date first if its example is one. A
 * parameter keeps its markers for the run, so a correction can strike one off. Each marker is drawn from a hash of the
 * parameter and its kind, the next free value from there, so a parameter is sent the same markers in every run
 * whatever order the endpoints are found in.
 */
public final class UniqueValueMarkers {

    private static final long FIRST_PRIME = 1_000_003L;
    private static final int PRIMES_SPREAD = 8_000_000;
    private static final int FIRST_TEXT = 36 * 36 * 36;
    private static final int TEXTS_SPREAD = 36 * 36 * 36 * 35;
    private static final int RADIX = 36;
    private static final LocalDate FIRST_DAY = LocalDate.of(2021, 2, 13);
    private static final int DAYS_SPREAD = 3650;
    private static final DateTimeFormatter MIDNIGHT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'00:00:00'Z'",
            Locale.ROOT);
    private static final Set<String> ISSUED = ConcurrentHashMap.newKeySet();
    private static final Map<String, List<Kind>> BY_TYPE = new HashMap<>();
    private static final List<Kind> ANY = Arrays.asList(Kind.TEXT, Kind.NUMBER, Kind.DATE, Kind.EMAIL);
    private static final List<Kind> DATE_FIRST = Arrays.asList(Kind.DATE, Kind.TEXT, Kind.NUMBER, Kind.EMAIL);

    static {
        Arrays.asList("boolean", "checkbox", "radio", "hidden").forEach(type -> BY_TYPE.put(type,
                Collections.emptyList()));
        Arrays.asList("integer", "number", "tel").forEach(type -> BY_TYPE.put(type, Arrays.asList(Kind.NUMBER)));
        BY_TYPE.put("date", Arrays.asList(Kind.DATE));
        BY_TYPE.put("date-time", Arrays.asList(Kind.DATE));
        BY_TYPE.put("uuid", Arrays.asList(Kind.UUID));
        BY_TYPE.put("email", Arrays.asList(Kind.EMAIL));
        BY_TYPE.put("password", Arrays.asList(Kind.TEXT));
    }

    private final Map<String, List<String>> fields = new HashMap<>();
    private final Set<String> used = new HashSet<>();

    private enum Kind { TEXT, NUMBER, DATE, EMAIL, UUID }

    /**
     * @param parameter the parameter, named so no other endpoint's parameter of the same name shares it
     * @param type its type as the API document or the page's input gives it, or empty
     * @param example the value the document or the page gives it, or empty
     * @return its markers, in the order to try them; none for true or false, a choice or a hidden input
     */
    public List<String> forField(final String parameter, final String type, final String example) {
        return fields.computeIfAbsent(parameter, name -> made(name, type, example));
    }

    /** @param value a value sent @return whether a run's markers made it, so it is safe to show */
    public static boolean isMarker(final String value) {
        return value != null && ISSUED.contains(value);
    }


    /**
     * @param value a value to send a field
     * @param most the most characters the columns its value reaches hold
     * @return it cut to fit; a marker cut short is a marker too, so the mapping still links it
     */
    public static String cut(final String value, final int most) {
        if (value.length() <= most) {
            return value;
        }
        final String cut = value.substring(0, most);
        if (isMarker(value)) {
            ISSUED.add(cut);
        }
        return cut;
    }

    private List<String> made(final String parameter, final String type, final String example) {
        final Optional<DateTimeFormatter> format = SentDates.formatOf(example);
        final List<Kind> kinds = BY_TYPE.getOrDefault(type, format.isPresent() ? DATE_FIRST : ANY);
        return kinds.stream().map(kind -> marker(kind, hashOf(parameter + " " + kind),
                format.orElse("date-time".equals(type) ? MIDNIGHT : DateTimeFormatter.ISO_LOCAL_DATE)))
                .collect(Collectors.toList());
    }

    private static int hashOf(final String text) {
        final CRC32 crc = new CRC32();
        crc.update(text.getBytes(StandardCharsets.UTF_8));
        return (int) (crc.getValue() & Integer.MAX_VALUE);
    }

    private String marker(final Kind kind, final int hash, final DateTimeFormatter format) {
        for (int step = 0;; step++) {
            final String marker = candidate(kind, hash + step, format);
            if (used.add(marker)) {
                ISSUED.add(marker);
                return marker;
            }
        }
    }

    private static String candidate(final Kind kind, final int at, final DateTimeFormatter format) {
        if (kind == Kind.NUMBER) {
            return primeFrom(FIRST_PRIME + at % PRIMES_SPREAD);
        }
        if (kind == Kind.DATE) {
            return format.format(FIRST_DAY.plusDays(at % DAYS_SPREAD));
        }
        if (kind == Kind.UUID) {
            return UUID.nameUUIDFromBytes(("airgap " + at).getBytes(StandardCharsets.UTF_8)).toString();
        }
        final String text = TextMarkers.START + Integer.toString(FIRST_TEXT + at % TEXTS_SPREAD, RADIX);
        return kind == Kind.EMAIL ? text + "@example.invalid" : text;
    }

    private static String primeFrom(final long from) {
        long number = from % 2 == 0 ? from + 1 : from;
        while (!isPrime(number)) {
            number += 2;
        }
        return Long.toString(number);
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
