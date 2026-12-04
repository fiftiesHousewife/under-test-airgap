package io.github.fiftieshousewife.airgap.localstart.explore;

import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;

// A request the application answers: its method, its address without a query, and its fields, each with the value a
// page gave it. A field is hidden if a form hides it, and optional (sent only in its own turn) if a script names it or,
// for a GET found by two links, only one gives it; a route known only from a descriptor or a page's file is no link.
// A form with named buttons is a route for each, sent pressed, as an old page often acts only on the button it was
// sent; the button's name is empty if none. It counts its tries, those answered with a 2xx, the new statements they
// found, the times it was sent back to a start page, and tries since it last gained a field (see Candidates).
@Getter(AccessLevel.PACKAGE)
final class Route {

    private final String method;
    private final URL url;
    private final Map<String, String> fields = new LinkedHashMap<>();
    @Getter(AccessLevel.NONE)
    private final Set<String> optional = new HashSet<>();
    @Getter(AccessLevel.NONE)
    private final Set<String> hidden = new HashSet<>();
    @Getter(AccessLevel.NONE)
    private final Set<String> partly = new HashSet<>();
    @Getter(AccessLevel.NONE)
    private boolean linked = true;
    private final String button;
    private final Map<String, String> pressed;
    private String serverError;
    private int tries;
    private int found;
    private int answered;
    private int bounces;
    @Getter(AccessLevel.NONE)
    private int roundFrom;

    Route(final String method, final URL url) {
        this(method, url, Collections.singletonMap("", Collections.emptyMap()));
    }

    private Route(final String method, final URL url, final Map<String, Map<String, String>> button) {
        this.method = method;
        this.url = url;
        this.button = button.keySet().iterator().next();
        this.pressed = Collections.unmodifiableMap(button.values().iterator().next());
    }

    // A route known only to exist, from a web app's descriptor or a page's own file: no link, so no word on its fields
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
        roundFrom = fields.containsKey(name) ? roundFrom : tries;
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
            roundFrom = tries;
            fields.put(name, "");
            optional.add(name);
        }
    }

    // Takes the fields of the same route found elsewhere; for a GET found by two links, a field only one of them gives
    // is optional, so the address is also sent as linked without it
    void merge(final Route other) {
        if ("GET".equals(method) && linked && other.linked) {
            fields.keySet().stream().filter(name -> !other.fields.containsKey(name)).forEach(partly::add);
            other.fields.keySet().stream().filter(name -> !fields.containsKey(name)).forEach(partly::add);
        }
        linked |= other.linked;
        other.fields.forEach((name, given) -> {
            if (other.optional.contains(name)) {
                addOptional(name);
            } else {
                addField(name, given);
            }
        });
        hidden.addAll(other.hidden);
    }

    void tried(final int newStatements, final int status) {
        tries++;
        found += newStatements;
        answered += status / 100 == 2 ? 1 : 0;
    }

    void failedBecause(final String why) {
        serverError = serverError == null ? why : serverError;
    }

    // Its tries since it last gained a field: a field gained starts its rounds of tries again, with every field at its
    // best first
    int roundTries() {
        return tries - roundFrom;
    }

    // Neither tried nor sent back to a start page yet
    boolean isUntried() {
        return tries == 0 && bounces == 0;
    }

    // Sent back to a start page, such as a login, so not yet reached: tried again later, a few times
    void bounced() {
        bounces++;
    }
}
