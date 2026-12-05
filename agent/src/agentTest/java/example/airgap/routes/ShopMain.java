package example.airgap.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import javax.servlet.ServletException;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

// A Spring MVC application's DispatcherServlet, started on Spring's mock servlet context as a container would start
// it, with one controller: run under the agent to show its routes are kept.
public final class ShopMain {

    private ShopMain() {
    }

    /** The shop's one controller. */
    @SuppressFBWarnings(value = "SPRING_ENDPOINT", justification = "A test controller no request ever reaches")
    @Controller
    public static class Orders {
        @GetMapping("/orders/search")
        String search(@RequestParam("customer") final String customer) {
            return "orders";
        }
    }

    /** The shop's Spring configuration. */
    @Configuration
    @EnableWebMvc
    @Import(Orders.class)
    public static class Shop {
    }

    /**
     * @param arguments none
     * @throws ServletException if the servlet can't start
     */
    public static void main(final String... arguments) throws ServletException {
        final AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.register(Shop.class);
        new DispatcherServlet(context).init(new MockServletConfig(new MockServletContext(), "shop"));
    }
}
