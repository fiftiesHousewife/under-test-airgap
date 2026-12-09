package io.github.fiftieshousewife.airgap.localstart.web;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Addresses made through URI, as URL's own constructors are deprecated: one that won't parse is malformed. */
public final class Urls {

    private static final Pattern BRACES = Pattern.compile("%7[Bb]([^%/]*)%7[Dd]");
    private static final Pattern IN_BRACES = Pattern.compile("(?:%7[Bb]|\\{)([^%/{}]*)(?:%7[Dd]|})");

    private Urls() {
    }

    /**
     * @param address an absolute address, such as http://localhost:8080/
     * @return it as a URL
     * @throws MalformedURLException if it isn't an absolute address
     */
    public static URL of(final String address) throws MalformedURLException {
        try {
            return new URI(address).toURL();
        } catch (URISyntaxException | IllegalArgumentException wrong) {
            throw malformed(address, wrong);
        }
    }

    /**
     * @param base the application's root, such as http://localhost:8080/shop, its context path included
     * @return it as a folder, ending in a slash, without a query
     * @throws MalformedURLException if it won't parse
     */
    public static URL root(final URL base) throws MalformedURLException {
        final String path = base.getPath().endsWith("/") ? base.getPath() : base.getPath() + "/";
        return withoutQuery(onHost(base, path));
    }

    /**
     * @param root the application's root, from {@link #root(URL)}
     * @param address an address from the application's root, such as /orders, as an application registers it
     * @return the address below the root: /shop/orders for a root of /shop/
     * @throws MalformedURLException if the address won't parse
     */
    public static URL under(final URL root, final String address) throws MalformedURLException {
        return resolve(root, address.startsWith("/") ? address.substring(1) : address);
    }

    /**
     * @param base the address a link is on
     * @param link the link, relative or absolute
     * @return the address the link goes to
     * @throws MalformedURLException if the link won't parse
     */
    public static URL resolve(final URL base, final String link) throws MalformedURLException {
        try {
            final URI from = base.toURI();
            final URI rooted = from.getRawPath() == null || from.getRawPath().isEmpty() ? from.resolve("/") : from;
            return rooted.resolve(new URI(link)).toURL();
        } catch (URISyntaxException | IllegalArgumentException wrong) {
            throw malformed(link, wrong);
        }
    }

    /**
     * @param url an address
     * @return it with no query or fragment
     * @throws MalformedURLException if it can't be written again
     */
    public static URL withoutQuery(final URL url) throws MalformedURLException {
        try {
            return new URI(url.getProtocol(), null, url.getHost(), url.getPort(), url.getPath(), null, null).toURL();
        } catch (URISyntaxException | IllegalArgumentException wrong) {
            throw malformed(url.toString(), wrong);
        }
    }

    /**
     * @param base the application's address
     * @param path a path that may hold characters a URI doesn't, such as an API document's {clientId}
     * @return the path on the application's host and port, each such character escaped
     * @throws MalformedURLException if it can't be written
     */
    public static URL onHost(final URL base, final String path) throws MalformedURLException {
        try {
            return new URI(base.getProtocol(), null, base.getHost(), base.getPort(), path, null, null).toURL();
        } catch (URISyntaxException | IllegalArgumentException wrong) {
            throw malformed(path, wrong);
        }
    }

    /**
     * @param path an address's path
     * @return it as a person reads it, with an API document's braces, {clientId}, not their escapes
     */
    public static String shown(final String path) {
        return BRACES.matcher(path).replaceAll("{$1}");
    }

    /**
     * @param path an address's path
     * @return the name of each part of it still in braces, {clientId} or its escape, as an API document writes a
     *     path's parameter before it is given a value; none if every part has one
     */
    public static List<String> unfilled(final String path) {
        final List<String> names = new ArrayList<>();
        final Matcher found = IN_BRACES.matcher(path);
        while (found.find()) {
            names.add(found.group(1));
        }
        return names;
    }

    private static MalformedURLException malformed(final String address, final Exception wrong) {
        final MalformedURLException malformed = new MalformedURLException("not an address: " + address);
        malformed.initCause(wrong);
        return malformed;
    }
}
