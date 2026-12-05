package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Getter;

/**
 * How the loop explores an application once each start is ready (the settings' {@code explore}): its address, on this
 * machine only; the pages to start from; values to give fields by their name, such as a login's; words of addresses
 * never to request, always logging out and a login's picture check (a CAPTCHA), which the explorer never fetches, and
 * the project's own; how many requests to send at most, and how many in a row may find nothing new before it stops.
 */
@Getter
public final class ExploreSettings {

    private static final List<String> KEYS = Arrays.asList("base", "start", "values", "avoid", "requests", "patience");
    private static final List<String> LOCAL = Arrays.asList("localhost", "127.0.0.1", "[::1]");
    private static final int DEFAULT_REQUESTS = 400;
    private static final List<String> AVOIDED = Arrays.asList("logout", "exit", "captcha", "kaptcha",
            "validatecode", "verifycode");
    private static final int DEFAULT_PATIENCE = 80;

    private final URL base;
    private final List<String> start;
    private final Map<String, String> values;
    private final List<String> avoid;
    private final int requests;
    private final int patience;

    private ExploreSettings(final Map<?, ?> read) throws MalformedURLException {
        this.base = Urls.of(Values.text(read, "base", ""));
        this.start = read.containsKey("start") ? Values.texts(read, "start") : Collections.singletonList("/");
        this.values = Collections.unmodifiableMap(Values.textMap(read, "values"));
        final List<String> avoided = new ArrayList<>(AVOIDED);
        avoided.addAll(Values.texts(read, "avoid"));
        this.avoid = Collections.unmodifiableList(avoided);
        this.requests = Values.number(read, "requests", DEFAULT_REQUESTS);
        this.patience = Values.number(read, "patience", DEFAULT_PATIENCE);
    }

    /**
     * @param read the settings' {@code explore} object, empty if they have none
     * @return how to explore, or null if they say nothing of it
     * @throws IllegalArgumentException if its base isn't an http address on this machine, or it has a key it shouldn't
     */
    public static ExploreSettings of(final Map<?, ?> read) {
        if (read.isEmpty()) {
            return null;
        }
        Values.onlyKnown(read, KEYS, "explore");
        try {
            return onThisMachine(new ExploreSettings(read));
        } catch (MalformedURLException wrong) {
            throw new IllegalArgumentException("explore's base isn't an address: " + wrong.getMessage(), wrong);
        }
    }

    // Whether the explorer may send a request to the address: on the application's host and port, holding no word to
    // avoid, in any case
    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "An address is matched to the words to avoid in"
            + " any case, so that more is avoided, never less")
    boolean allows(final URL url) {
        final String address = url.toString().toLowerCase(Locale.ROOT);
        return base.getHost().equals(url.getHost()) && base.getPort() == url.getPort()
                && avoid.stream().noneMatch(address::contains);
    }

    // Whether the explorer may send a route: its address allowed, and the button it presses named by no word to avoid,
    // such as a test that sends a message
    boolean allows(final Route route) {
        final String button = route.getButton().toLowerCase(Locale.ROOT);
        return allows(route.getUrl()) && avoid.stream().noneMatch(button::contains);
    }

    private static ExploreSettings onThisMachine(final ExploreSettings settings) {
        if (!"http".equals(settings.base.getProtocol()) || !LOCAL.contains(settings.base.getHost())) {
            throw new IllegalArgumentException("explore's base must be an http address on this machine"
                    + " (localhost, 127.0.0.1 or [::1]): '" + settings.base + "'");
        }
        return settings;
    }
}
