package io.github.fiftieshousewife.airgap.localstart.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A page is served at its path below a folder Spring Boot or a container serves from, else at its own path in a war;
// never one under WEB-INF or templates, nor a library's page: Javadoc's, or one under a package's folder in a jar
class ServedPagesTest {

    private static Object at(final String name) {
        return ServedPages.addressesOf(new Resource(name, "<html></html>"));
    }

    @Test
    void servesTheApplicationsPagesAndNoLibrarysPage() {
        assertAll(
                () -> assertThat(at("static/index.html")).isEqualTo(Collections.singletonList("/index.html")),
                () -> assertThat(at("owners/list.jsp")).isEqualTo(Collections.singletonList("/owners/list.jsp")),
                () -> assertThat(at("WEB-INF/jsp/owners.jsp")).isEqualTo(Collections.emptyList()),
                () -> assertThat(at("net/fortuna/ical4j/util/package.html")).isEqualTo(Collections.emptyList()),
                () -> assertThat(at("overview.html")).isEqualTo(Collections.emptyList()));
    }

    // A library's page is never the application's, whatever folder it is in, so a country's folder needs no list; the
    // application's own pages in such a folder are served
    @Test
    void servesNoPageFromALibrarysJarButTheApplicationsOwnInACountrysFolder() {
        assertAll(
                () -> assertThat(ServedPages.addressesOf(new Resource("uk/gov/tz/europe-london.html", "<html></html>",
                        true))).isEqualTo(Collections.emptyList()),
                () -> assertThat(at("de/index.html")).isEqualTo(Collections.singletonList("/de/index.html")));
    }
}
