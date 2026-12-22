package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The settings a solve's request holds, as {@code "__airgapSolve": {"rows": "made", "given": {"clientId": 2}}}:
 * each a text, and {@code given} the values of fields an earlier create made, such as the ids of its rows.
 */
public final class SolveOptions {

    private final Map<?, ?> marker;

    private SolveOptions(final Map<?, ?> marker) {
        this.marker = marker;
    }

    /**
     * @param request the request's body as it was sent, or anything else for a request with no settings
     * @return its settings
     */
    public static SolveOptions of(final Object request) {
        final Object parsed = request instanceof String ? parsed((String) request) : null;
        final Object marker = parsed instanceof Map ? ((Map<?, ?>) parsed).get("__airgapSolve") : null;
        return new SolveOptions(marker instanceof Map ? (Map<?, ?>) marker : Collections.emptyMap());
    }

    /** @return the setting's text, or null when the request doesn't hold it */
    public String option(final String name) {
        final Object v = marker.get(name);
        return v == null ? null : String.valueOf(v);
    }

    private static Object parsed(final String text) {
        try {
            return JsonText.parseKeepingWholeNumbers(text);
        } catch (IllegalArgumentException notJson) {
            return null;
        }
    }

    /**
     * @param body the body the solve starts from
     * @return the body with each given field's value in place of the one it had, and each field given as null left
     *     out, as an application reading JSON tells a null it was sent from a field it was not
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> withGiven(final Map<String, Object> body) {
        final Object given = marker.get("given");
        if (!(given instanceof Map)) {
            return body;
        }
        final Map<String, Object> out = new LinkedHashMap<>(body);
        ((Map<String, Object>) given).forEach((field, value) -> {
            if (value == null) {
                out.remove(field);
            } else {
                out.put(field, value);
            }
        });
        return out;
    }
}
