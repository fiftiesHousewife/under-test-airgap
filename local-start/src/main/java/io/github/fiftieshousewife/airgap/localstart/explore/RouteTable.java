package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The routes the explorer knows, each once by its method, path and button, the fields of each sighting merged; which to
// try next; and each try counted, unless the request was sent back to a start page.
final class RouteTable {

    static final String DESCRIPTOR = "WEB-INF/web.xml";
    static final String FRAGMENT = "META-INF/web-fragment.xml";
    private static final Pattern MAPPED = Pattern.compile("<url-pattern>\\s*(/[^<*\\s]*)\\s*</url-pattern>");
    private static final String SERVED_FROM_JARS = "META-INF/resources/";

    private static final int FIRST = 1_000;
    private Predicate<Route> allowed = route -> false;
    private Map<String, String> known = Collections.emptyMap();
    private final Map<String, Route> routes = new LinkedHashMap<>();
    private final Set<String> starts = new HashSet<>();

    // The start pages; each of the application's own pages, at its own address, and every route it names, read as from
    // its root; and each address its web app's descriptors map a page or a servlet to exactly, so a page no other links
    // to, such as one for debugging, is requested too
    void seed(final ExploreSettings settings, final List<Resource> pages) throws IOException {
        allowed = settings::allows;
        known = settings.getValues();
        routes.clear();
        for (final String start : settings.getStart()) {
            final URL url = new URL(settings.getBase(), start);
            starts.add(url.getPath());
            add(new Route("GET", url));
        }
        final URL root = new URL(settings.getBase(), "/");
        for (final Resource page : pages) {
            PageReader.routes(new Page(root, 0, page.getText())).forEach(this::add);
            for (final String address : addressesOf(page)) {
                add(Route.mapped(new URL(root, address)));
            }
        }
    }

    // Each address a descriptor maps exactly; else a page's own, if it can be requested
    private static List<String> addressesOf(final Resource page) {
        final String name = page.getName();
        return name.endsWith(DESCRIPTOR) || name.endsWith(FRAGMENT) ? mapped(page.getText()) : ownAddress(name);
    }

    private static List<String> mapped(final String descriptor) {
        final List<String> addresses = new ArrayList<>();
        final Matcher mapped = MAPPED.matcher(descriptor);
        while (mapped.find()) {
            addresses.add(mapped.group(1));
        }
        return addresses;
    }

    // Its path, as the container serves it (one in a jar's META-INF/resources from the root), unless under WEB-INF,
    // which is never served
    private static List<String> ownAddress(final String name) {
        if (name.startsWith("WEB-INF/") || name.contains("/WEB-INF/")) {
            return Collections.emptyList();
        }
        final String served = name.startsWith(SERVED_FROM_JARS) ? name.substring(SERVED_FROM_JARS.length()) : name;
        return Collections.singletonList("/" + served);
    }

    Route next() {
        return routes.values().stream().max(Comparator.comparingInt(this::priority))
                .orElseThrow(IllegalStateException::new);
    }

    Collection<Route> all() {
        return routes.values();
    }

    // First a form the settings give values for, such as a login, so what is behind it is reached; then by the route's
    // own
    private int priority(final Route route) {
        final boolean given = route.getFields().keySet().stream().anyMatch(known::containsKey);
        return route.priority() + (given && route.getTries() == 0 ? FIRST : 0);
    }

    // A try, unless the request was sent back to a start page, such as the login, from another
    void counted(final Route route, final Page page, final int found) {
        final String ended = page.getUrl().getPath();
        final boolean back = !ended.equals(route.getUrl().getPath()) && starts.contains(ended);
        if (back && found == 0) {
            route.bounced();
        } else {
            route.tried(found, page.getStatus());
        }
    }

    void add(final Route route) {
        if (allowed.test(route)) {
            routes.merge(route.key(), route, (kept, other) -> {
                kept.merge(other);
                return kept;
            });
        }
    }
}
