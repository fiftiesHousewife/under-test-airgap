package io.github.fiftieshousewife.airgap.localstart.explore;

import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;

// A request the application answers: its method, its address without a query, and the fields it takes, each with the
// value the page gave it, if any, and which of them are optional (named by a script, which may or may not send them);
// and how often it has been tried, answered with a 2xx, and how many new statements it found. A form with named
// buttons is a route for each, sent with the button pressed, as a browser sends it, since an old application's page
// often acts only on the button it was sent (a create, a save) and otherwise shows the form again. A route answered
// with a server error (5xx) keeps why, from the first time (see ServerError). The button's name is empty if none.
@Getter(AccessLevel.PACKAGE)
final class Route {

    private static final int MOST_BOUNCES = 3;
    private final String method;
    private final URL url;
    private final Map<String, String> fields = new LinkedHashMap<>();
    private final Set<String> optional = new HashSet<>();
    private final Set<String> hidden = new HashSet<>();
    private final Set<String> partly = new HashSet<>();
    private boolean linked = true;
    private final String button;
    private final Map<String, String> pressed;
    private String serverError;
    private int tries;
    private int found;
    private int answered;
    private int bounces;

    Route(final String method, final URL url) {
        this(method, url, Collections.singletonMap("", Collections.emptyMap()));
    }

    private Route(final String method, final URL url, final Map<String, Map<String, String>> button) {
        this.method = method;
        this.url = url;
        this.button = button.keySet().iterator().next();
        this.pressed = button.values().iterator().next();
    }

    // A route known only to exist, from a web app's descriptor or a page's own file, not from a link: it says nothing of
    // the fields the route takes
    static Route mapped(final URL url) {
        final Route route = new Route("GET", url);
        route.linked = false;
        return route;
    }

    // The same form, sent with the named button pressed: the fields a browser sends for it
    Route pressing(final String name, final Map<String, String> sent) {
        final Route pressing = new Route(method, url, Collections.singletonMap(name, sent));
        pressing.fields.putAll(fields);
        pressing.optional.addAll(optional);
        pressing.hidden.addAll(hidden);
        pressing.partly.addAll(partly);
        return pressing;
    }


    String key() {
        return method + " " + url.getPath() + (button.isEmpty() ? "" : " [" + button + "]");
    }

    Map<String, String> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    void addField(final String name, final String given) {
        optional.remove(name);
        fields.merge(name, given, (old, other) -> old.isEmpty() ? other : old);
    }

    // A form's hidden field, such as a token the application checks, which may change each time a page is shown
    void addHidden(final String name, final String given) {
        addField(name, given);
        hidden.add(name);
    }

    boolean isHidden(final String name) {
        return hidden.contains(name);
    }

    boolean isOptional(final String name) {
        return optional.contains(name) || partly.contains(name);
    }

    // A field a script may send, unless a form or a query already gives it
    void addOptional(final String name) {
        if (!fields.containsKey(name)) {
            fields.put(name, "");
            optional.add(name);
        }
    }

    // Takes the fields of the same route found elsewhere; for a GET, a field only one of them gives is optional, so the
    // address is also sent as linked without it
    void merge(final Route other) {
        final Set<String> partial = new HashSet<>(fields.keySet());
        partial.addAll(other.fields.keySet());
        partial.removeIf(name -> !linked || !other.linked || fields.containsKey(name) && other.fields.containsKey(name));
        linked |= other.linked;
        other.fields.forEach((name, given) -> {
            if (other.optional.contains(name)) {
                addOptional(name);
            } else {
                addField(name, given);
            }
        });
        hidden.addAll(other.hidden);
        partly.addAll("GET".equals(method) ? partial : Collections.emptySet());
    }

    void tried(final int newStatements, final int status) {
        tries++;
        found += newStatements;
        answered += status / 100 == 2 ? 1 : 0;
    }

    void failedBecause(final String why) {
        serverError = serverError == null ? why : serverError;
    }

    // Neither tried nor sent back to a start page yet
    boolean isUntried() {
        return tries == 0 && bounces == 0;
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
