package io.github.fiftieshousewife.airgap.localstart.explore.login;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The headers sent with every request: the login's and the settings', and each a login by a header keeps (see
 * HeaderLogin), in place of the one it kept before, as a login again gets a new token; none once dropped, as a login
 * again asks for its code without the token that ended.
 */
public final class KeptHeaders {

    private final Map<String, String> headers = new LinkedHashMap<>();
    private final Set<String> kept = new HashSet<>();

    /**
     * @param login the headers a login sends
     * @param settings the headers the settings send, in place of the login's of the same name
     */
    public KeptHeaders(final Map<String, String> login, final Map<String, String> settings) {
        headers.putAll(login);
        headers.putAll(settings);
    }

    /**
     * @param name the header's name
     * @param value the value sent from now on, in place of the one this kept before; null to send none
     * @return whether it is sent from now on, or dropped: false for one the login or the settings send
     */
    public boolean keep(final String name, final String value) {
        if (headers.containsKey(name) && !kept.contains(name)) {
            return false;
        }
        if (value == null) {
            headers.remove(name);
        } else {
            headers.put(name, value);
        }
        kept.add(name);
        return true;
    }

    /** @return each header to send, by its name */
    public Map<String, String> all() {
        return Collections.unmodifiableMap(headers);
    }
}
