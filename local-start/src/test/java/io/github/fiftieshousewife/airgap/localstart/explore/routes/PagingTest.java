package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import org.junit.jupiter.api.Test;

// An address that answers with JSON may be a list a grid's script pages through, so it is given the paging fields to
// be tried again, besides any of its own; a page of HTML or a failure isn't.
class PagingTest {

    private static Route offered(final String body, final int status) throws MalformedURLException {
        final URL url = URI.create("http://localhost:8080/staff_pageQuery.action").toURL();
        final Route route = new Route("GET", url);
        PageReader.offerPaging(route, new Page(url, status, body));
        return route;
    }

    @Test
    void givesAListAnsweredTheFieldsOfItsPaging() throws MalformedURLException {
        final Route filtered = new Route("GET", URI.create("http://localhost:8080/staff_pageQuery.action").toURL());
        filtered.addOptional("name");
        PageReader.offerPaging(filtered, new Page(filtered.getUrl(), 200, "[]"));
        final Route list = offered(" {\"total\":2,\"rows\":[]}", 200);
        assertAll(
                () -> assertThat(list.getFields()).containsEntry("page", "1").containsEntry("rows", "10")
                        .containsEntry("size", "10").containsEntry("limit", "10"),
                () -> assertThat(offered("<html></html>", 200).getFields()).isEmpty(),
                () -> assertThat(offered("{\"error\":1}", 500).getFields()).isEmpty(),
                () -> assertThat(filtered.getFields()).containsKeys("name", "page", "rows"));
    }
}
