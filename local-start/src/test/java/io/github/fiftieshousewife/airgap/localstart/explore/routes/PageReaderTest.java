package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A field a script names as a data grid's column is one it sends: a form's own when named inside the form, as a grid
// of check boxes in it, else an optional one of each address the page's scripts name, as a grid posting its edited
// row. A query's value a template fills in as the page is rendered is left empty, as a form's is, even encoded.
class PageReaderTest {

    private static final String PAGE = "<form action=\"zone_add.action\" method=\"post\"><input name=\"name\">"
            + "<table><th data-options=\"field:'subareaid',checkbox:true\"></th></table></form>"
            + "<script>var columns = [{field : 'arrivecity'}, {field : 'staff.id'}];"
            + " $.post('order_add.action', rowData);</script>";

    @Test
    void givesTheFieldsScriptsNameToTheirFormOrTheAddressesTheyPost() throws MalformedURLException {
        final URL page = URI.create("http://localhost:8080/zone.jsp").toURL();
        final Map<String, Route> routes = PageReader.routes(new Page(page, 200, PAGE)).stream()
                .collect(Collectors.toMap(Route::key, route -> route, (one, other) -> one));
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
}
