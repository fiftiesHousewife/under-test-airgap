package io.github.fiftieshousewife.airgap.localstart.explore;

import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// A request the application answers: its method, its address without a query, and the fields it takes, each with the
// value the page gave it, if any, and which of them are optional (named by a script, which may or may not send them);
// and how often it has been tried, answered with a 2xx, and how many new statements it found.
final class Route {

    private static final int MOST_BOUNCES = 3;
    private final String method;
    private final URL url;
    private final Map<String, String> fields = new LinkedHashMap<>();
    private final Set<String> optional = new HashSet<>();
    private int tries;
    private int found;
    private int answered;
    private int bounces;

    Route(final String method, final URL url) {
        this.method = method;
        this.url = url;
    }

    String getMethod() {
        return method;
    }

    URL getUrl() {
        return url;
    }

    String key() {
        return method + " " + url.getPath();
    }

    Map<String, String> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    void addField(final String name, final String given) {
        optional.remove(name);
        fields.merge(name, given, (old, other) -> old.isEmpty() ? other : old);
    }

    // A field a script may send, unless a form or a query already gives it
    void addOptional(final String name) {
        if (!fields.containsKey(name)) {
            fields.put(name, "");
            optional.add(name);
        }
    }

    boolean isOptional(final String name) {
        return optional.contains(name);
    }

    // Takes the fields of the same route found elsewhere
    void merge(final Route other) {
        other.fields.forEach((name, given) -> {
            if (other.isOptional(name)) {
                addOptional(name);
            } else {
                addField(name, given);
            }
        });
    }

    int getTries() {
        return tries;
    }

    int getFound() {
        return found;
    }

    int getAnswered() {
        return answered;
    }

    void tried(final int newStatements, final int status) {
        tries++;
        found += newStatements;
        answered += status / 100 == 2 ? 1 : 0;
    }

    // Sent back to a start page, such as a login, so not yet reached: tried again later, a few times
    void bounced() {
        bounces++;
    }

    // Higher first: a route that found new statements is tried again before one tried as often that found none, and one
    // sent back to a start page after those not yet tried; one with no fields, every try of which is the same, is tried
    // once, and one sent back again and again no more
    int priority() {
        if (bounces >= MOST_BOUNCES || fields.isEmpty() && tries > 0) {
            return Integer.MIN_VALUE / 2;
        }
        return found * 3 - tries - bounces;
    }
}
