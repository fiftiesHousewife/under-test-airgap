package io.github.fiftieshousewife.airgap.localstart.web;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;

/** Addresses made through URI, as URL's own constructors are deprecated: one that won't parse is malformed. */
public final class Urls {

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

    private static MalformedURLException malformed(final String address, final Exception wrong) {
        final MalformedURLException malformed = new MalformedURLException("not an address: " + address);
        malformed.initCause(wrong);
        return malformed;
    }
}
