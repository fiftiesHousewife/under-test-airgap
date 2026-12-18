package io.github.fiftieshousewife.airgap.testbench.explore.request;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.EqualsAndHashCode;

/**
 * One create request's values by field path: those chosen for a try, or the body of a past success. A field with no
 * value isn't sent.
 */
@EqualsAndHashCode
public final class RequestValues {

    private static final RequestValues EMPTY = new RequestValues(Collections.emptyMap());

    private final Map<String, String> byPath;

    private RequestValues(final Map<String, String> byPath) {
        this.byPath = byPath;
    }

    /**
     * @param byPath each field's value, by its whole path; a NULL value is a field not sent
     * @return the values, a copy
     */
    public static RequestValues of(final Map<String, String> byPath) {
        final Map<String, String> sent = new LinkedHashMap<>();
        byPath.forEach((path, value) -> {
            if (value != null) {
                sent.put(path, value);
            }
        });
        return new RequestValues(Collections.unmodifiableMap(sent));
    }

    /** @return the values of a request that sends no field */
    public static RequestValues none() {
        return EMPTY;
    }

    /**
     * @param path a field's path
     * @return its value; none if the request doesn't send it
     */
    public Optional<String> valueOf(final FieldPath path) {
        return Optional.ofNullable(byPath.get(path.getText()));
    }

    /**
     * @param path a field's path
     * @return whether the request sends it
     */
    public boolean has(final FieldPath path) {
        return byPath.containsKey(path.getText());
    }

    /**
     * @param path a field's path
     * @param value the value it is sent
     * @return these values, with the field sent that value
     */
    public RequestValues with(final FieldPath path, final String value) {
        final Map<String, String> changed = new LinkedHashMap<>(byPath);
        changed.put(path.getText(), value);
        return of(changed);
    }

    /** @return the paths of the fields the request sends, in the order they were given */
    public Set<FieldPath> paths() {
        final Set<FieldPath> paths = new LinkedHashSet<>();
        byPath.keySet().forEach(path -> paths.add(FieldPath.of(path)));
        return paths;
    }

    @Override
    public String toString() {
        return byPath.toString();
    }
}
