package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The routes a page names: each form, with its method and fields (inputs, selects and text areas, by name, with the
// values the page gives them); and each link, script or address in its scripts' strings that names a page or an action
// (a .action, .do, .jsp, .html or .json address, as an old application's scripts name the requests they send), with
// the fields of its query. A JSP's ${...} before an address is dropped. Stylesheets, scripts and images are passed
// over. A field a script names, as a data grid names its columns ({@code field: 'arrivecity'}), is one the script
// sends: a form's own if named inside it, else an optional one of each address the page's scripts name.
@SuppressFBWarnings(value = "REDOS", justification = "Run only on the pages of the application on this machine,"
        + " read whole up to a megabyte")
final class PageReader {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
    private static final Pattern FORM = Pattern.compile("<form\\b([^>]*)>(.*?)</form>", FLAGS);
    private static final Pattern FIELD = Pattern.compile("<(?:input|select|textarea)\\b([^>]*)>", FLAGS);
    private static final Pattern LINK = Pattern.compile("\\b(?:href|src|action)\\s*=\\s*[\"']([^\"'#]+)[\"']", FLAGS);
    private static final Pattern SCRIPTED = Pattern.compile(
            "[\"']((?:\\$\\{[^}]*}\\s*)?/?[\\w./-]+\\.(?:action|do|jsp|json|html?)(?:\\?[^\"'\\s]*)?)[\"']");
    private static final Pattern STATIC = Pattern.compile("\\.(?:css|js|png|gif|jpe?g|ico|svg|woff2?|ttf)$", FLAGS);
    private static final Pattern SCRIPT_FIELD = Pattern.compile("\\bfield\\s*:\\s*[\"']([\\w.]+)[\"']");
    private static final Pattern EXPRESSION = Pattern.compile("^\\$\\{[^}]*}\\s*");
    private static final Map<String, Pattern> ATTRIBUTES = new ConcurrentHashMap<>();
    private static final List<String> BUTTONS = Arrays.asList("submit", "button", "image", "reset", "file");

    private PageReader() {
    }

    static List<Route> routes(final Page page) {
        final List<Route> routes = forms(page);
        final URL from = from(page);
        routes.addAll(linked(LINK.matcher(page.getBody()), from));
        final List<String> named = named(FORM.matcher(page.getBody()).replaceAll(""));
        for (final Route scripted : linked(SCRIPTED.matcher(page.getBody()), from)) {
            named.forEach(scripted::addOptional);
            routes.add(scripted);
        }
        return routes;
    }

    // The routes a page's links, or the addresses in its scripts, name, but no stylesheet, script or image
    private static List<Route> linked(final Matcher link, final URL from) {
        final List<Route> routes = new ArrayList<>();
        while (link.find()) {
            final Route route = route(from, link.group(1), "GET");
            if (route != null && !STATIC.matcher(route.getUrl().getPath()).find()) {
                routes.add(route);
            }
        }
        return routes;
    }

    // What an address the page names is relative to: the page, or, for a JSON answer, which a page loads, the root
    private static URL from(final Page page) {
        return page.isJson() ? route(page.getUrl(), "/", "GET").getUrl() : page.getUrl();
    }

    private static List<Route> forms(final Page page) {
        final List<Route> routes = new ArrayList<>();
        final Matcher form = FORM.matcher(page.getBody());
        while (form.find()) {
            final Route route = route(page.getUrl(), attribute(form.group(1), "action"),
                    attribute(form.group(1), "method").toUpperCase(Locale.ROOT));
            if (route != null) {
                fields(form.group(2), route);
                routes.add(route);
            }
        }
        return routes;
    }

    private static void fields(final String form, final Route route) {
        final Matcher field = FIELD.matcher(form);
        while (field.find()) {
            final String name = attribute(field.group(1), "name");
            if (!name.isEmpty() && !BUTTONS.contains(attribute(field.group(1), "type").toLowerCase(Locale.ROOT))) {
                route.addField(name, attribute(field.group(1), "value"));
            }
        }
        named(form).forEach(name -> route.addField(name, ""));
    }

    // The fields a script names, as a data grid's columns
    private static List<String> named(final String text) {
        final List<String> names = new ArrayList<>();
        final Matcher name = SCRIPT_FIELD.matcher(text);
        while (name.find()) {
            names.add(name.group(1));
        }
        return names;
    }

    // The route an address names, from the page it is on, its query's fields added; null if it isn't one
    private static Route route(final URL page, final String address, final String method) {
        try {
            final URL url = new URL(page, EXPRESSION.matcher(address.trim()).replaceFirst(""));
            final Route route = new Route("POST".equals(method) ? method : "GET",
                    new URL(url.getProtocol(), url.getHost(), url.getPort(), url.getPath()));
            query(url.getQuery(), route);
            return url.getProtocol().startsWith("http") ? route : null;
        } catch (MalformedURLException | UnsupportedEncodingException notAnAddress) {
            return null;
        }
    }

    private static void query(final String query, final Route route) throws UnsupportedEncodingException {
        for (final String pair : query == null ? new String[0] : query.split("&")) {
            final int equals = pair.indexOf('=');
            if (equals > 0) {
                route.addField(URLDecoder.decode(pair.substring(0, equals), "UTF-8"),
                        URLDecoder.decode(pair.substring(equals + 1), "UTF-8"));
            }
        }
    }

    private static String attribute(final String attributes, final String name) {
        final Matcher value = ATTRIBUTES.computeIfAbsent(name,
                each -> Pattern.compile("\\b" + each + "\\s*=\\s*[\"']([^\"']*)[\"']", FLAGS)).matcher(attributes);
        return value.find() ? value.group(1) : "";
    }
}
