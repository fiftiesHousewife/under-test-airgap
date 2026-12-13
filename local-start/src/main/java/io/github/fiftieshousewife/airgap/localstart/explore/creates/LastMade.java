package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Each create's last request that got a 2xx, without its id, so a row can be made afresh by sending it again (see
 * ParentRows for the table the create made its row in).
 */
public final class LastMade {

    private final Map<String, Map.Entry<Map<String, String>, Sent>> requests = new HashMap<>();

    /**
     * @param create the create, as METHOD /path
     * @param request the values a try that got a 2xx sent, and its request
     */
    public void succeeded(final String create, final Map.Entry<Map<String, String>, Sent> request) {
        requests.put(create, new AbstractMap.SimpleImmutableEntry<>(request.getKey(),
                ServerFaults.withoutId(request.getValue())));
    }

    /**
     * @param create the create, as METHOD /path
     * @return its last 2xx request's values and the request, without the id it was sent with; none if it got none
     */
    public Optional<Map.Entry<Map<String, String>, Sent>> request(final String create) {
        return Optional.ofNullable(requests.get(create));
    }
}
