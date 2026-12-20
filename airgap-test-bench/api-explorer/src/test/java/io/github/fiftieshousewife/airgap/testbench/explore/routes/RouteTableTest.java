package io.github.fiftieshousewife.airgap.testbench.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.classpath.Resource;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The routes start from the start pages, each of the application's own pages at its own address (none under WEB-INF nor
// a template; one in a jar's META-INF/resources or the class path's static from the root), each address a descriptor
// maps exactly, and each link a page names, its quotes escaped or not. A field only some links to a GET give is
// optional, but a mapping is no link. A route that deletes waits until every other has been tried, and every other on
// its path has a 2xx or is spent, so a row the explorer made is read before it is deleted; a link whose fields have no
// value yet until those that have values have been. A try sent back to a start page counts as a bounce, not a try, and
// the run of tries finding nothing new leaves out a route's first.
class RouteTableTest {

    private static RouteTable seeded(final String start, final Resource... pages) throws IOException {
        return seededAt("http://localhost:8080", start, pages);
    }

    private static RouteTable seededAt(final String base, final String start, final Resource... pages)
            throws IOException {
        return RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"" + base + "\","
                + " \"start\": [\"" + start + "\"]}")), Arrays.asList(pages), null);
    }

    private static Route route(final RouteTable routes, final String key) {
        return routes.all().stream().filter(route -> key.equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    private static Page answered(final String path) throws MalformedURLException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, "");
    }

    @Test
    void asksForTheApplicationsOwnPagesBelowItsContextPath() throws IOException {
        assertThat(seededAt("http://localhost:8080/shop", "/shop/", new Resource("static/about.html", "")).all()
                .stream().map(Route::key)).containsExactlyInAnyOrder("GET /shop/", "GET /shop/about.html");
    }

    @Test
    void startsFromEveryPageTheApplicationHoldsOrMapsAndEveryLink() throws IOException {
        final RouteTable routes = seeded("/", new Resource("WEB-INF/web.xml", "<servlet-mapping><url-pattern>"
                + "/debug/cache.jsp</url-pattern></servlet-mapping><url-pattern>/api/*</url-pattern>"),
                new Resource("index.jsp", "<fmt:param value=\"<a href=\\\"./migrate.jsp\\\">\"/>"),
                new Resource("WEB-INF/jsp/hidden.jsp", ""), new Resource("META-INF/resources/help.html", ""),
                new Resource("static/about.html", ""), new Resource("templates/welcome.html", ""));
        assertThat(routes.all().stream().map(Route::key).collect(Collectors.toList())).containsExactlyInAnyOrder(
                "GET /", "GET /debug/cache.jsp", "GET /migrate.jsp", "GET /index.jsp", "GET /help.html",
                "GET /about.html");
    }

    @Test
    void followsALibrarysLinksOnlyFromAPageItServesAndFromWhereItServesIt() throws IOException {
        final RouteTable routes = seeded("/", new Resource("zoneinfo/Africa/index.html",
                "<a href=\"Abidjan.ics\">Abidjan</a>", true), new Resource("META-INF/resources/docs/index.html",
                "<a href=\"guide.html\">guide</a>", true));
        assertThat(routes.all().stream().map(Route::key).collect(Collectors.toList())).containsExactlyInAnyOrder(
                "GET /", "GET /docs/index.html", "GET /docs/guide.html");
    }

    @Test
    void sendsAnAddressBareWhenOnlySomeLinksGiveItsQueryButNotForAMapping() throws IOException {
        final RouteTable routes = seeded("/", new Resource("WEB-INF/menu.jsp", "<a href=\"/orders.jsp\">all</a>"),
                new Resource("WEB-INF/user.jsp", "<a href=\"/orders.jsp?customer=c7\">theirs</a>"
                        + "<a href=\"/customer.jsp?customer=c7\">them</a>"),
                new Resource("WEB-INF/web.xml", "<url-pattern>/customer.jsp</url-pattern>"));
        assertAll(
                () -> assertThat(route(routes, "GET /orders.jsp").isOptional("customer")).isTrue(),
                () -> assertThat(route(routes, "GET /customer.jsp").isOptional("customer")).isFalse());
    }

    @Test
    void triesARouteThatDeletesOnlyOnceEveryOtherHasBeenTried() throws IOException {
        final RouteTable routes = seeded("/order-delete.jsp", new Resource("WEB-INF/menu.jsp",
                "<a href=\"/orders.jsp\">orders</a>"));
        final List<String> order = Arrays.asList(next(routes), next(routes));
        assertThat(order).containsExactly("GET /orders.jsp", "GET /order-delete.jsp");
    }

    @Test
    void triesALinkWhoseFieldsHaveNoValueYetAfterThoseWhoseHave() throws IOException {
        final RouteTable routes = seeded("/orders.jsp", new Resource("WEB-INF/menu.jsp",
                "<a href=\"/order-lines.jsp?orderId=\">lines</a><form action=\"/orders.jsp\" method=\"post\">"
                        + "<input type=\"hidden\" name=\"url\" value=\"\"></form>"));
        final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
        final Route first = routes.next(candidates::isReady);
        routes.counted(first, answered(first.getUrl().getPath()), 0);
        final Route second = routes.next(candidates::isReady);
        routes.counted(second, answered(second.getUrl().getPath()), 0);
        assertAll(
                () -> assertThat(Arrays.asList(first.key(), second.key()))
                        .containsExactlyInAnyOrder("GET /orders.jsp", "POST /orders.jsp"),
                () -> assertThat(routes.next(candidates::isReady).key()).isEqualTo("GET /order-lines.jsp"));
    }

    @Test
    void countsABounceApartFromATryAndSpendsARouteWithNoFieldsOnceTried() throws IOException {
        final RouteTable routes = seeded("/login.jsp", new Resource("WEB-INF/menu.jsp",
                "<a href=\"/orders.jsp\">orders</a>"));
        final Route orders = route(routes, "GET /orders.jsp");
        routes.counted(orders, answered("/login.jsp"), 0);
        final boolean spentAfterBounce = routes.getBudget().isAllSpent() || Budget.SPENT == routes.priorityOf(orders);
        routes.counted(orders, answered("/orders.jsp"), 0);
        assertAll(
                () -> assertThat(orders.getBounces()).isEqualTo(1),
                () -> assertThat(orders.getTries()).isEqualTo(1),
                () -> assertThat(spentAfterBounce).isFalse(),
                () -> assertThat(routes.priorityOf(orders)).isEqualTo(Budget.SPENT));
    }

    @Test
    void deletesARowOnlyOnceEveryOtherRouteOnItsPathHasA2xx() throws IOException {
        final RouteTable routes = seeded("/home");
        final String inPath = "{\"parameters\": [{\"name\": \"thingId\", \"in\": \"path\"}]}";
        ApiDocument.operations("{\"openapi\": \"3.0.3\", \"paths\": {\"/things\": {\"post\": {}},"
                + " \"/things/{thingId}\": {\"get\": " + inPath + ", \"delete\": " + inPath + "}}}",
                Urls.of("http://localhost:8080/"))
                .forEach(operation -> routes.add(Requests.of(operation, Collections.emptySet())));
        final Route read = routes.all().stream().filter(route -> "GET".equals(route.getMethod())
                && route.getUrl().getPath().startsWith("/things/")).findFirst().orElseThrow(IllegalStateException::new);
        routes.counted(read, new Page(read.getUrl(), 404, ""), 0);
        routes.counted(route(routes, "POST /things"), answered("/things"), 0);
        routes.counted(route(routes, "GET /home"), answered("/home"), 0);
        final Route afterTheCreate = routes.next(ignoredEach -> true);
        routes.counted(read, new Page(read.getUrl(), 200, ""), 0);
        assertAll(
                () -> assertThat(afterTheCreate).isSameAs(read),
                () -> assertThat(routes.next(ignoredEach -> true).getMethod()).isEqualTo("DELETE"));
    }

    private static String next(final RouteTable routes) throws MalformedURLException {
        final Route route = routes.next(ignoredEach -> true);
        routes.counted(route, answered(route.getUrl().getPath()), 0);
        return route.key();
    }
}
