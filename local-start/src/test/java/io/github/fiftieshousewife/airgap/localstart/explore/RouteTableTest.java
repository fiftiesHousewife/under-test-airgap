package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// Besides the start pages, the explorer requests each of the application's own pages at its own address (but none
// under WEB-INF, which is never served, and one in a jar's META-INF/resources from the root), each address its web
// app's descriptors map exactly, and each link a page names, its quotes escaped or not. Found by the Openfire trial,
// whose debugging pages no page links to, but its descriptor maps, and whose index page writes a link in a string.
class RouteTableTest {

    @Test
    void requestsEveryPageItsDescriptorsMapAndEveryLink() throws IOException {
        final RouteTable routes = new RouteTable();
        routes.seed(ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"http://localhost:9090\"}")),
                Arrays.asList(new Resource("WEB-INF/web.xml", "<servlet-mapping><url-pattern>/muc-room-cache.jsp"
                        + "</url-pattern></servlet-mapping><url-pattern>/dwr/*</url-pattern>"),
                        new Resource("index.jsp", "<fmt:param value=\"<a href=\\\"./blowfish-migration.jsp\\\">\"/>"),
                        new Resource("WEB-INF/jsp/hidden.jsp", ""),
                        new Resource("META-INF/resources/help.html", "")));
        assertThat(routes.all().stream().map(Route::key).collect(Collectors.toList())).containsExactlyInAnyOrder(
                "GET /", "GET /muc-room-cache.jsp", "GET /blowfish-migration.jsp", "GET /index.jsp",
                "GET /help.html");
    }

    // Found by the Openfire trial: its pubsub page lists the shared service's nodes when linked bare, and a user's own
    // when linked with ?username=, so a field only some links give is optional, and the best try is the bare link; but
    // a descriptor's mapping is no link, so its address says nothing of the fields it takes
    @Test
    void sendsAnAddressBareWhenOnlySomeLinksGiveItsQuery() throws IOException {
        final RouteTable routes = new RouteTable();
        routes.seed(ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"http://localhost:9090\"}")),
                Arrays.asList(new Resource("WEB-INF/menu.jsp", "<a href=\"/nodes.jsp\">all</a>"),
                        new Resource("WEB-INF/user.jsp", "<a href=\"/nodes.jsp?username=alice\">hers</a>"
                                + "<a href=\"/user.jsp?username=alice\">her page</a>"),
                        new Resource("WEB-INF/web.xml", "<url-pattern>/user.jsp</url-pattern>")));
        final Candidates candidates = new Candidates(Collections.emptyMap());
        assertAll(
                () -> assertThat(candidates.forTry(route(routes, "GET /nodes.jsp"))).isEmpty(),
                () -> assertThat(candidates.forTry(route(routes, "GET /user.jsp"))).containsKey("username"));
    }

    private static Route route(final RouteTable routes, final String key) {
        return routes.all().stream().filter(route -> key.equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
    }
}
