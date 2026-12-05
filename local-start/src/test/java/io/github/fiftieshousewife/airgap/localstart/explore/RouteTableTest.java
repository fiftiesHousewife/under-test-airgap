package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The routes start from the start pages, each of the application's own pages at its own address (none under WEB-INF nor
// a template; one in a jar's META-INF/resources or the class path's static from the root), each address a descriptor
// maps exactly, and each link a page names, its quotes escaped or not. A field only some links to a GET give is
// optional, but a mapping is no link. A route that deletes waits until every other has been tried, and a link whose
// fields have no value yet until those that have values have been. A try sent back to a start page counts as a bounce,
// not a try, and the run of tries finding nothing new leaves out a route's first.
class RouteTableTest {

    private static RouteTable seeded(final String start, final Resource... pages) throws IOException {
        return RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"http://localhost:8080\","
                + " \"start\": [\"" + start + "\"]}")), Arrays.asList(pages), null);
    }

    private static Route route(final RouteTable routes, final String key) {
        return routes.all().stream().filter(route -> key.equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    // An answer that ended at the path
    private static Page answered(final String path) throws MalformedURLException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, "");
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
        final Candidates candidates = new Candidates(Collections.emptyMap());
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
    void countsABounceApartFromATryAndLeavesFirstTriesOutOfTheQuietRun() throws IOException {
        final RouteTable routes = seeded("/login.jsp", new Resource("WEB-INF/menu.jsp",
                "<a href=\"/orders.jsp\">orders</a>"));
        final Route orders = route(routes, "GET /orders.jsp");
        routes.counted(orders, answered("/login.jsp"), 0);
        final int afterBounce = routes.triesInARowFindingNothing();
        routes.counted(orders, answered("/orders.jsp"), 0);
        final int afterFirstTry = routes.triesInARowFindingNothing();
        routes.counted(orders, answered("/orders.jsp"), 0);
        assertAll(
                () -> assertThat(orders.getBounces()).isEqualTo(1),
                () -> assertThat(orders.getTries()).isEqualTo(2),
                () -> assertThat(afterBounce).isZero(),
                () -> assertThat(afterFirstTry).isEqualTo(1),
                () -> assertThat(routes.triesInARowFindingNothing()).isEqualTo(2));
    }

    private static String next(final RouteTable routes) throws MalformedURLException {
        final Route route = routes.next(each -> true);
        routes.counted(route, answered(route.getUrl().getPath()), 0);
        return route.key();
    }

    @Test
    void addsEachRouteTheApplicationRegistered(@TempDir final Path folder) throws IOException {
        final Path routes = Files.write(folder.resolve("calls-routes.jsonl"), Arrays.asList(
                "{\"method\":\"POST\",\"path\":\"/orders/admin\",\"selectors\":[\"action=cancel\"]}"),
                StandardCharsets.UTF_8);
        final RouteTable table = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": [\"/\"]}")), Arrays.asList(), routes.toFile());
        assertThat(route(table, "POST /orders/admin").getFields()).containsEntry("action", "cancel");
    }
}
