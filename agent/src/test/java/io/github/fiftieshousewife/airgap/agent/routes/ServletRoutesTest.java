package io.github.fiftieshousewife.airgap.agent.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.servlet.ServletConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletRegistration;
import org.junit.jupiter.api.Test;

// A container's servlets, as Servlet 3.0 lists them: each mapping a route for any method, sorted by path, the context
// root's "" written as "/", a wildcard kept, a JSP mapped as a servlet named by its name, and the container's own
// servlets left out. A container before 3.0, with no list, gives none.
class ServletRoutesTest {

    private static <T> T answering(final Class<T> type, final Map<String, Object> answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (ignoredProxy, method, ignoredArguments) -> answers.get(method.getName())));
    }

    private static ServletRegistration servlet(final String name, final String type, final String... mappings) {
        final Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("getName", name);
        answers.put("getClassName", type);
        answers.put("getMappings", Arrays.asList(mappings));
        return answering(ServletRegistration.class, answers);
    }

    private static ServletConfig startedIn(final Map<String, Object> context) {
        return answering(ServletConfig.class,
                Collections.singletonMap("getServletContext", answering(ServletContext.class, context)));
    }

    private static List<String> lines(final ServletConfig config) {
        return ServletRoutes.of(config).stream().map(Route::line).collect(Collectors.toList());
    }

    @Test
    void listsEachServletsMappingsForAnyMethod() {
        final Map<String, ServletRegistration> servlets = new LinkedHashMap<>();
        servlets.put("orders", servlet("orders", "example.Orders", "/orders", "/orders/*"));
        servlets.put("home", servlet("home", "example.Home", ""));
        servlets.put("terms", servlet("terms", null, "/terms"));
        servlets.put("jsp", servlet("jsp", "org.eclipse.jetty.jsp.JettyJspServlet", "*.jsp"));
        servlets.put("default", servlet("default", "org.apache.catalina.servlets.DefaultServlet", "/"));
        assertThat(lines(startedIn(Collections.singletonMap("getServletRegistrations", servlets)))).containsExactly(
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/\",\"handler\":\"example.Home\"}",
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/orders\",\"handler\":\"example.Orders\"}",
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/orders/*\",\"handler\":\"example.Orders\"}",
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/terms\",\"handler\":\"terms\"}");
    }

    @Test
    void listsNoneFromAContainerBeforeServlet3() {
        final Collection<Route> routes = ServletRoutes.of(startedIn(Collections.emptyMap()));
        assertThat(routes).isEmpty();
    }
}
