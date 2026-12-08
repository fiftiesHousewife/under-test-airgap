package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Values unique in a run, one a parameter, for the parameters nothing better is known for, so the mapping maps each
 * parameter to the column its value reaches with no other parameter's value alike: a whole number, a large prime;
 * otherwise text, a short distinct pattern. A parameter keeps its marker for the run, so a correction can strike it
 * off.
 */
public final class Markers {

    private static final long FIRST_PRIME = 1_000_003L;
    private static final int FIRST_TEXT = 36 * 36 * 36;
    private static final int RADIX = 36;
    private static final Set<String> ISSUED = ConcurrentHashMap.newKeySet();

    private final Map<String, List<String>> fields = new HashMap<>();
    private long lastPrime = FIRST_PRIME - 2;
    private int texts;

    /**
     * @param field the parameter, named so no other endpoint's parameter of the same name shares it
     * @param type its type as the API document gives it, or empty
     * @return its marker, none for true or false
     */
    public List<String> forField(final String field, final String type) {
        return fields.computeIfAbsent(field, name -> made(type));
    }

    /** @param value a value sent @return whether a run's markers made it, so it is safe to show */
    public static boolean isMarker(final String value) {
        return ISSUED.contains(value);
    }

    private List<String> made(final String type) {
        if ("boolean".equals(type)) {
            return Collections.emptyList();
        }
        final String marker = "integer".equals(type) || "number".equals(type) ? nextPrime()
                : "ag" + Integer.toString(FIRST_TEXT + texts++, RADIX);
        ISSUED.add(marker);
        return Collections.singletonList(marker);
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
