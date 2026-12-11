package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.OptionalCheck;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

// A request to the application: its method, its address without a query, and its fields, each with the value a page
// gave it and the type of input a page shows it as. A field is optional (sent only in its own turn) if a script names
// it, only one of two links to a GET gives it, an API document doesn't require it, or a 400 said it can't go with the
// others. A field a 400 named as missing is required (see OptionalCheck). A route only a descriptor, a page's file or
// an API document holds is no link; a document's is sent as its operation says. Each named button is a route.
@Getter
public final class Route {

    private final String method;
    private final URL url;
    private final Map<String, String> fields = new LinkedHashMap<>();
    @Getter(AccessLevel.NONE) private final Set<String> optional = new HashSet<>();
    @Getter(AccessLevel.NONE) private final Map<String, String> inputs = new HashMap<>();
    @Getter(AccessLevel.NONE) private final Set<String> partly = new HashSet<>();
    private final Set<String> required = new TreeSet<>();
    @Getter(AccessLevel.PACKAGE) private boolean linked = true;
    private final String button;
    @Getter(AccessLevel.PACKAGE) private final Map<String, String> pressed;
    @Setter(AccessLevel.PACKAGE) private Operation operation;
    private int tries;
    @Getter(AccessLevel.PACKAGE) private int found;
    private int answered;
    @Getter(AccessLevel.PACKAGE) private int bounces;
    @Getter(AccessLevel.NONE) private int roundFrom;
    private final OptionalCheck check = new OptionalCheck();

    Route(final String method, final URL url) {
        this(method, url, Collections.singletonMap("", Collections.emptyMap()));
    }

    private Route(final String method, final URL url, final Map<String, Map<String, String>> button) {
        this.method = method;
        this.url = url;
        this.button = button.keySet().iterator().next();
        this.pressed = Collections.unmodifiableMap(button.values().iterator().next());
    }

    public static Route mapped(final String method, final URL url) {
        final Route route = new Route(method, url);
        route.linked = false;
        return route;
    }

    Route pressing(final String name, final Map<String, String> sent) {
        final Route pressing = new Route(method, url, Collections.singletonMap(name, sent));
        pressing.linked = false;
        pressing.merge(this);
        pressing.partly.addAll(partly);
        return pressing;
    }

    public String key() {
        return method + " " + url.getPath() + (button.isEmpty() ? "" : " [" + button + "]");
    }

    public Map<String, String> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    void addField(final String name, final String given) {
        roundFrom = fields.containsKey(name) && !optional.contains(name) ? roundFrom : tries;
        optional.remove(name);
        fields.merge(name, given, (old, other) -> old.isEmpty() ? other : old);
    }

    // A field a response said is missing, sent every time from then on
    void require(final String name) {
        required.add(name);
        partly.remove(name);
        addField(name, "");
    }

    void addInput(final String name, final String given, final String input) {
        addField(name, given);
        inputs.put(name, input);
    }

    String inputOf(final String name) {
        return inputs.getOrDefault(name, "");
    }

    boolean isOptional(final String name) {
        return optional.contains(name) || partly.contains(name);
    }

    // A field a script may send, unless a form or a query already gives it
    void addOptional(final String name) {
        if (!fields.containsKey(name)) {
            fields.put(name, "");
            sendAlone(name);
        }
    }

    void sendAlone(final String name) {
        roundFrom = optional.add(name) ? tries : roundFrom;
    }

    // Takes the same route's fields found elsewhere; a GET's field only one of two links gives is sent only partly
    Route merge(final Route other) {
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
        inputs.putAll(other.inputs);
        return this;
    }

    void tried(final int newStatements, final int status) {
        tries++;
        found += newStatements;
        answered += status / 100 == 2 ? 1 : 0;
    }

    int roundTries() {
        return tries - roundFrom;
    }

    boolean isUntried() {
        return tries == 0 && bounces == 0;
    }

    // Sent back to a start page, such as a login, so not yet reached: tried again later, a few times
    void bounced() {
        bounces++;
    }
}
