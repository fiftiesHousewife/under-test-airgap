package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A field a script names as a data grid's column is one it sends: a form's own when named inside the form, as a grid
// of check boxes in it, else an optional one of each address the page's scripts name, as a grid posting its edited
// row. A query's value a template fills in as the page is rendered is left empty, as a form's is, even encoded. A link
// to a place in the same page is passed over, and one to a place in another page asks for that page.
// A 4xx or 5xx keeps the start of its body, long enough for an API's error on each field after its message for all of
// them; a 2xx keeps none
// An address that answers with JSON may be a list a grid's script pages through, so it is given the paging fields to
// be tried again, besides any of its own; a page of HTML or a failure isn't.
class PageReaderTest {
    private static final String PAGE = "<form action=\"zone_add.action\" method=\"post\"><input name=\"name\">"
            + "<table><th data-options=\"field:'subareaid',checkbox:true\"></th></table></form>"
            + "<script>var columns = [{field : 'arrivecity'}, {field : 'staff.id'}];"
            + " $.post('order_add.action', rowData);</script>";

    @Test
    void givesTheFieldsScriptsNameToTheirFormOrTheAddressesTheyPost() throws MalformedURLException {
        final URL page = URI.create("http://localhost:8080/zone.jsp").toURL();
        final Map<String, Route> routes = PageReader.routes(new Page(page, 200, PAGE)).stream()
                .collect(Collectors.toMap(Route::key, route -> route, (one, ignoredOther) -> one));
        final List<String> form = new ArrayList<>(routes.get("POST /zone_add.action").getFields().keySet());
        assertAll(
                () -> assertThat(form).containsExactly("name", "subareaid"),
                () -> assertThat(routes.get("GET /order_add.action").getFields())
                        .containsOnlyKeys("arrivecity", "staff.id"),
                () -> assertThat(routes.get("GET /order_add.action").isOptional("arrivecity")).isTrue(),
                () -> assertThat(routes.get("POST /zone_add.action").isOptional("subareaid")).isFalse());
    }

    @Test
    void leavesEmptyAQueryValueATemplateFillsInEvenWhenEncoded() throws MalformedURLException {
        final URL page = URI.create("http://localhost:8080/vets.html").toURL();
        final List<Route> routes = PageReader.routes(new Page(page, 200,
                "<a href=\"vets.html?size=5&page=__%24%7Bi%7D__\">next</a>"));
        assertThat(routes.get(0).getFields()).containsExactly(entry("size", "5"), entry("page", ""));
    }

    @Test
    void asksForTheLinkedPageWithoutItsPlaceInIt() throws MalformedURLException {
        final URL page = URI.create("http://localhost:8080/docs/index.html").toURL();
        final List<Route> routes = PageReader.routes(new Page(page, 200, "<a href=\"#totals\">totals</a>"
                + " <a href='#'>top</a> <a href=\"/docs/orders.html#totals\">orders</a>"));
        assertThat(routes.stream().map(Route::key)).containsExactly("GET /docs/orders.html");
    }

    @Test
    void keepsTheStartOfAnErrorsBodyLongEnoughForEachFieldAndASuccessesJsonButNotItsPage()
            throws MalformedURLException {
        final URL url = URI.create("http://localhost:8080/api/clients").toURL();
        final String body = "{\"defaultUserMessage\": \"Validation errors exist.\", \"errors\": ["
                + String.join(", ", Collections.nCopies(30, "{\"parameterName\": \"dateFormat\"}"))
                + ", {\"parameterName\": \"officeId\"}]}" + String.join("", Collections.nCopies(5_000, " x"));
        assertAll(
                () -> assertThat(new Page(url, 400, body).logged()).hasValueSatisfying(kept -> assertThat(kept)
                        .contains("\"parameterName\": \"officeId\"").hasSize(4_000)),
                () -> assertThat(new Page(url, 200, "{\"resourceId\": 7}").logged()).contains("{\"resourceId\": 7}"),
                () -> assertThat(new Page(url, 200, "<html><p>Saved</p></html>").logged()).isEmpty());
    }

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
