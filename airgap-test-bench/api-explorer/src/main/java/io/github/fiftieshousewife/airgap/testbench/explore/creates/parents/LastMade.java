package io.github.fiftieshousewife.airgap.testbench.explore.creates.parents;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Each create's last request that got a 2xx, without its id, so a row can be made afresh by sending it again (see
 * ParentRows for the table the create made its row in).
 */
public final class LastMade {

    private static final Pattern PATH_FIELD = Pattern.compile("\\{([^}/]+)}");

    private final Map<String, Map.Entry<Map<String, String>, Sent>> requests = new HashMap<>();

    /**
     * Keeps a try's values and request if it got a 2xx.
     *
     * @param create the create, as METHOD /path
     * @param status the status the try got
     * @param request the values the try sent, and its request
     */
    public void sent(final String create, final int status, final Map.Entry<Map<String, String>, Sent> request) {
        if (status / 100 == 2) {
            requests.put(create, new AbstractMap.SimpleImmutableEntry<>(request.getKey(),
                    ServerFaults.withoutId(request.getValue())));
        }
    }

    /**
     * @param create the create, as METHOD /path
     * @return its last 2xx request's values and the request, without the id it was sent with; none if it got none
     */
    public Optional<Map.Entry<Map<String, String>, Sent>> request(final String create) {
        return Optional.ofNullable(requests.get(create));
    }

    /**
     * @param create the create, as METHOD /path, such as POST /loans/{loanId}/charges
     * @param field the path field of a route that changes the row it made, such as chargeId
     * @param key the key of the row it made; none if it made none
     * @return the field with the key, and the values its last 2xx request sent each field in its path, such as loanId,
     *     so a route on the row it made is sent the parents it was made under; none if it made no row
     */
    public Map<String, String> rowOf(final String create, final String field, final Optional<String> key) {
        if (!key.isPresent()) {
            return Collections.emptyMap();
        }
        final Map<String, String> row = parentsOf(create);
        row.put(field, key.get());
        return row;
    }

    private Map<String, String> parentsOf(final String create) {
        final Map<String, String> parents = new LinkedHashMap<>();
        final Map<String, String> sent = request(create).map(Map.Entry::getKey).orElse(Collections.emptyMap());
        final Matcher field = PATH_FIELD.matcher(create);
        while (field.find()) {
            Optional.ofNullable(sent.get(field.group(1))).ifPresent(value -> parents.put(field.group(1), value));
        }
        return parents;
    }
}
