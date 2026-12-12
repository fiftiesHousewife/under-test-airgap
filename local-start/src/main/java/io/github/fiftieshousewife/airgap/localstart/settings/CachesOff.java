package io.github.fiftieshousewife.airgap.localstart.settings;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * The settings that turn a Spring application's caches off, in local start and in its tests: Spring's cache
 * abstraction and Hibernate's second-level and query caches. The explorer reads the data each request met from the
 * SQL it sent, and a request a cache served sends none: its test, starting with an empty cache, would read rows it was
 * never given. A cache only makes a request faster, so the application behaves as it would without one. WHY is
 * written beside each setting.
 */
public final class CachesOff {

    public static final String WHY = "turns the application's caches off, so each request's data shows in its SQL";
    private static final String HIBERNATE = "spring.jpa.properties.hibernate.cache.";

    private CachesOff() {
    }

    /** @return each setting's name and value */
    public static Map<String, String> settings() {
        final Map<String, String> settings = new LinkedHashMap<>();
        settings.put("spring.cache.type", "none");
        settings.put(HIBERNATE + "use_second_level_cache", "false");
        settings.put(HIBERNATE + "use_query_cache", "false");
        return Collections.unmodifiableMap(settings);
    }

    /**
     * @param settings settings by name, each with its value and why it is written
     * @return them, with each of these that they don't hold
     */
    public static Map<String, String[]> addedTo(final Map<String, String[]> settings) {
        final Map<String, String[]> all = new TreeMap<>(settings);
        settings().forEach((name, value) -> all.putIfAbsent(name, new String[] {value, WHY}));
        return all;
    }
}
