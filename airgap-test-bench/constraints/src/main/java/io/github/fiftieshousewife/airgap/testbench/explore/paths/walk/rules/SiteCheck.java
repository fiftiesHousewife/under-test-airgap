package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Each exception a request met, as the agent recorded it, matched by its frames to the site of a rule path reading
 * wrote. Path reading finds every site before the first request; an exception at no rule's site is a defect in path
 * reading.
 */
public final class SiteCheck {

    private static final int SHOWN = 200;

    private final Set<String> sites;

    /** @param sites the rules' sites, as class.method:line with the class's simple name */
    public SiteCheck(final Collection<String> sites) {
        this.sites = new HashSet<>(sites);
    }

    /** @return the site of the innermost frame a rule holds, or empty where none does */
    public Optional<String> siteOf(final List<String> frames) {
        return frames.stream()
                .map(SiteCheck::simple)
                .filter(sites::contains)
                .findFirst();
    }

    /**
     * @param causes the exception's causes, each as its class and message
     * @return a line saying the database refused the request, or the rule's site the exception reached, or that no
     *     rule holds it, with its frames
     */
    public String checked(final String thrown, final List<String> frames, final List<String> causes) {
        return causes.stream()
                .filter(SiteCheck::isTheDatabases)
                .findFirst()
                .map(cause -> String.format(Locale.ROOT, "%s from the database, a rule on its rows: %s", thrown,
                        cause.length() > SHOWN ? cause.substring(0, SHOWN) : cause))
                .orElseGet(() -> checked(thrown, frames));
    }

    private String checked(final String thrown, final List<String> frames) {
        return siteOf(frames)
                .map(site -> String.format(Locale.ROOT, "%s at %s, a rule's site", thrown, site))
                .orElseGet(() -> String.format(Locale.ROOT, "%s at no rule's site, a defect in path reading: %s",
                        thrown, String.join(", ", frames)));
    }

    // A cause a JDBC driver threw, such as a unique key's violation: SQLException and the drivers' own kinds of it
    static boolean isTheDatabases(final String cause) {
        final String type = cause.split(": ", 2)[0];
        return type.contains("SQL") && type.endsWith("Exception");
    }

    // A frame as path reading writes a site: its class without the package
    static String simple(final String frame) {
        final int method = frame.lastIndexOf('.', frame.lastIndexOf(':'));
        return frame.substring(frame.lastIndexOf('.', method - 1) + 1);
    }
}
