package io.github.fiftieshousewife.airgap.agent.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import javax.servlet.ServletException;
import org.apache.struts.action.ActionServlet;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

// Struts 1's actions, as its ActionServlet has them once started: each at its path under the servlet's *.do mapping,
// its fields its form bean's setters or dynamic properties, a DispatchAction a route for each method chosen by its
// parameter, and an action that only forwards with no handler.
class Struts1RoutesTest {

    private static List<String> lines() throws ServletException {
        final MockServletConfig config = new MockServletConfig(new MockServletContext("classpath:struts1"), "action");
        final ActionServlet servlet = new ActionServlet();
        servlet.init(config);
        try {
            return Struts1Routes.of(servlet).stream().map(Route::line).collect(Collectors.toList());
        } finally {
            servlet.destroy();
        }
    }

    @Test
    void listsEachActionWithADispatchActionsMethods() throws ServletException {
        final String start = "{\"framework\":\"struts1\",\"method\":\"*\",\"path\":";
        assertThat(lines()).containsExactlyInAnyOrder(
                start + "\"/orders.do\",\"fields\":[\"address\"],\"selectors\":[\"method=list\"],\"handler\":\""
                        + OrdersDispatch.class.getName() + ".list\"}",
                start + "\"/orders.do\",\"fields\":[\"address\"],\"selectors\":[\"method=save\"],\"handler\":\""
                        + OrdersDispatch.class.getName() + ".save\"}",
                start + "\"/search.do\",\"fields\":[\"query\"],\"handler\":\"" + SearchAction.class.getName()
                        + ".execute\"}",
                start + "\"/about.do\"}");
    }
}
