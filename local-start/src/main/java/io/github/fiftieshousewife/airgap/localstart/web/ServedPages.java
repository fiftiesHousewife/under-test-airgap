package io.github.fiftieshousewife.airgap.localstart.web;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The application's own pages, read from its war, class path or a web app kept in the project, and the address each
 * is served at: a JSP's or an HTML page's own, or each a web app's descriptor maps, so the explorer reaches pages no
 * menu shows. A library's jar serves pages only from the folders Spring Boot and servlet containers serve, such as
 * META-INF/resources/ and static/: not ical4j's time zones at its root, zoneinfo/Europe/London.ics, nor its descriptor.
 */
public final class ServedPages {

    static final String DESCRIPTOR = "WEB-INF/web.xml";
    static final String FRAGMENT = "META-INF/web-fragment.xml";
    private static final Pattern URL_PATTERN = Pattern.compile("<url-pattern>\\s*(/[^<*\\s]*)\\s*</url-pattern>");
    private static final List<String> SERVED_FROM_ROOT = Arrays.asList("META-INF/resources/", "static/", "public/",
            "resources/");
    private static final List<String> NEVER_SERVED = Arrays.asList("WEB-INF/", "META-INF/", "templates/");
    private static final Pattern LIBRARY_PAGE = Pattern.compile("(?:(?:com|org|net|io|javax|jakarta|edu|de|uk|fr|nl"
            + "|ch|it|ru|cn|jp|lombok|freemarker|groovy|kotlin|scala|liquibase)/.*|(?:.*/)?(?:package|overview"
            + "|package-summary|package-frame|allclasses-frame)\\.html)");
    private static final List<String> READ = Arrays.asList(".jsp", ".html", ".htm", ".xhtml", DESCRIPTOR,
            FRAGMENT);

    private ServedPages() {
    }

    /**
     * @param name a file's path in the application's war or class path
     * @return whether it is a file the explorer reads for the requests it names: a JSP or an HTML page, or a web app's
     *     descriptor, which maps its pages and servlets to addresses
     */
    public static boolean reads(final String name) {
        return READ.stream().anyMatch(name::endsWith);
    }

    /**
     * @param page one of the application's pages, or a web app's descriptor
     * @return the addresses it is served at; none for a page that is never served itself
     */
    public static List<String> addressesOf(final Resource page) {
        final String name = page.getName();
        if (page.isFromALibrary() && SERVED_FROM_ROOT.stream().noneMatch(name::startsWith)) {
            return Collections.emptyList();
        }
        return name.endsWith(DESCRIPTOR) || name.endsWith(FRAGMENT) ? mapped(page.getText()) : ownAddress(name);
    }

    private static List<String> mapped(final String descriptor) {
        final List<String> addresses = new ArrayList<>();
        final Matcher mapped = URL_PATTERN.matcher(descriptor);
        while (mapped.find()) {
            addresses.add(mapped.group(1));
        }
        return addresses;
    }

    // Its path, as a container or Spring Boot serves it: one in a jar's META-INF/resources, or in static, public or
    // resources on the class path, from the root; none under WEB-INF, nor a template, which is never served itself,
    // nor a library's page, such as Javadoc's package.html or a page under a package's folder, net/fortuna/..., which
    // no container serves from a jar
    private static List<String> ownAddress(final String name) {
        final String served = SERVED_FROM_ROOT.stream().filter(name::startsWith).findFirst()
                .map(folder -> name.substring(folder.length())).orElse(name);
        final boolean never = served.equals(name) && (NEVER_SERVED.stream().anyMatch(name::startsWith)
                || LIBRARY_PAGE.matcher(name).matches()) || name.contains("/WEB-INF/");
        return never ? Collections.emptyList() : Collections.singletonList("/" + served);
    }
}
