package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The routes a page names: each form, with its method and fields (inputs, selects and text areas, by name, with the
// values the page gives them), once for each named button but one that only leaves the form, such as a cancel (see
// Route); and each link, script or address in its scripts' strings that names a page or an action (a .action, .do,
// .jsp, .html or .json address, as an old application's scripts name the requests they send), with the fields of its
// query, as a template writes it made plain (see Templates); a link written inside a string, its quotes escaped
// (href=\\"page.jsp\\"), as a JSP or a script builds one, is read too. A link to a place in the same page (#totals)
// is passed over; one to a place in another (orders.html#totals) asks for that page. Stylesheets, scripts and images
// are passed over. A field a script names, as a data grid names its columns ({@code field: 'customerName'}), is one
// the script sends: a form's own if named inside it, else an optional one of each address the page's scripts name.
@SuppressFBWarnings(value = "REDOS", justification = "Run only on the pages of the application on this machine,"
        + " read whole up to a megabyte")
public final class PageReader {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
    private static final Pattern FORM = Pattern.compile("<form\\b([^>]*)>(.*?)</form>", FLAGS);
    private static final Pattern LINK = Pattern.compile(
            "\\b(?:href|src|action)\\s*=\\s*\\\\?[\"']([^\"'#\\\\][^\"'\\\\]*)\\\\?[\"']", FLAGS);
    private static final Pattern SCRIPTED = Pattern.compile(
            "[\"']((?:\\$\\{[^}]*}\\s*)?/?[\\w./-]+\\.(?:action|do|jsp|json|html?)(?:\\?[^\"'\\s]*)?)[\"']");
    private static final Pattern STATIC = Pattern.compile("\\.(?:css|js|png|gif|jpe?g|ico|svg|woff2?|ttf)$", FLAGS);
    private static final Pattern SCRIPT_FIELD = Pattern.compile("\\bfield\\s*:\\s*[\"']([\\w.]+)[\"']");
    private static final Map<String, Pattern> ATTRIBUTES = new ConcurrentHashMap<>();

    private static final Map<String, String> PAGING = new LinkedHashMap<>();

    static {
        Arrays.asList("page", "pageNumber").forEach(name -> PAGING.put(name, "1"));
        Arrays.asList("rows", "size", "pageSize", "limit").forEach(name -> PAGING.put(name, "10"));
        Arrays.asList("offset", "start").forEach(name -> PAGING.put(name, "0"));
    }

    private PageReader() {
    }

    public static List<Route> routes(final Page page) {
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
                final Map<String, Map<String, String>> buttons = FormFields.read(form.group(2), route);
                buttons.forEach((name, sent) -> routes.add(route.pressing(name, sent)));
                routes.addAll(buttons.isEmpty() ? Collections.singletonList(route) : Collections.emptyList());
            }
        }
        return routes;
    }

    // The fields a script names, as a data grid's columns
    static List<String> named(final String text) {
        final List<String> names = new ArrayList<>();
        final Matcher name = SCRIPT_FIELD.matcher(text);
        while (name.find()) {
            names.add(name.group(1));
        }
        return names;
    }

    // The route an address names, from the page it is on, its query's fields added; null if it isn't one
    private static Route route(final URL page, final String address, final String method) {
        final String plain = Templates.plain(address);
        if (plain == null) {
            return null;
        }
        try {
            final URL url = Urls.resolve(page, plain);
            final Route route = new Route("POST".equals(method) ? method : "GET",
                    Urls.withoutQuery(url));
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
                        Templates.value(URLDecoder.decode(pair.substring(equals + 1), "UTF-8")));
            }
        }
    }

    static String attribute(final String attributes, final String name) {
        final Matcher value = ATTRIBUTES.computeIfAbsent(name,
                each -> Pattern.compile("\\b" + each + "\\s*=\\s*[\"']([^\"']*)[\"']", FLAGS)).matcher(attributes);
        return value.find() ? value.group(1) : "";
    }

    // The fields a list's next page is asked for by, under the names the frameworks old applications use give them (a
    // jQuery EasyUI grid's page and rows, Spring Data's page and size, offset and limit, and others), which a grid's
    // script adds and no page names. An address that answered with JSON may be such a list, and a list's paged query
    // may be one the application sends only when asked for a page: so it is given them all, to be tried again.
    public static void offerPaging(final Route route, final Page page) {
        if (page.getStatus() / 100 == 2 && page.isJson() && !route.getFields().keySet().containsAll(PAGING.keySet())) {
            PAGING.forEach(route::addField);
        }
    }
}
