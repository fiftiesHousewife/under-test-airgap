package io.github.fiftieshousewife.airgap.agent.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import javax.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.servlet.mvc.ParameterizableViewController;

// A DispatcherServlet's routes, once its onRefresh has ended: each annotated handler's paths and HTTP methods, the
// fields it reads (a request parameter by its name, a form object by its setters, never a path variable), the
// parameters that choose it among handlers on one path, the method that handles it, and a JSON body's properties. An
// empty list is left out.
class SpringMvcRoutesTest {

    @Configuration
    @EnableWebMvc
    @Import(ShopController.class)
    static class Shop {
    }

    private static List<String> linesOf(final DispatcherServlet dispatcher) {
        return SpringMvcRoutes.of(dispatcher).stream().map(Route::line).sorted().collect(Collectors.toList());
    }

    @Configuration
    static class Legacy {
        @Bean
        SimpleUrlHandlerMapping legacyMapping() {
            return new SimpleUrlHandlerMapping(
                    Collections.singletonMap("/legacy.do", new ParameterizableViewController()));
        }
    }

    private static DispatcherServlet started(final Class<?> configuration) throws ServletException {
        final AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.register(configuration);
        final DispatcherServlet dispatcher = new DispatcherServlet(context);
        dispatcher.init(new MockServletConfig(new MockServletContext(), "shop"));
        return dispatcher;
    }

    @Test
    void listsEachAnnotatedRouteWithItsFieldsSelectorsAndHandler() throws ServletException {
        final String handler = "\"handler\":\"" + ShopController.class.getName() + ".";
        assertThat(linesOf(started(Shop.class))).containsExactly(
                "{\"framework\":\"spring-mvc\",\"method\":\"GET\",\"path\":\"/orders/search\","
                        + "\"fields\":[\"customer\",\"page\"]," + handler + "search\"}",
                "{\"framework\":\"spring-mvc\",\"method\":\"GET\",\"path\":\"/orders/{id}\","
                        + handler + "show\"}",
                "{\"framework\":\"spring-mvc\",\"method\":\"POST\",\"path\":\"/orders\","
                        + "\"fields\":[\"product\",\"quantity\"]," + handler + "place\"}",
                "{\"framework\":\"spring-mvc\",\"method\":\"POST\",\"path\":\"/orders/admin\","
                        + "\"fields\":[\"id\"],\"selectors\":[\"action=cancel\"]," + handler + "cancel\"}",
                "{\"framework\":\"spring-mvc\",\"method\":\"POST\",\"path\":\"/orders/admin\","
                        + "\"fields\":[\"id\"],\"selectors\":[\"action=refund\"]," + handler + "refund\"}",
                "{\"framework\":\"spring-mvc\",\"method\":\"PUT\",\"path\":\"/orders/{id}/note\","
                        + "\"fields\":[\"notify\"]," + handler + "note\",\"json_body\":true,"
                        + "\"body_fields\":[\"priority\",\"text\"]}");
    }

    @Test
    void listsEachPathAUrlMappingNamesForAnyMethod() throws ServletException {
        assertThat(linesOf(started(Legacy.class))).contains("{\"framework\":\"spring-mvc\",\"method\":\"*\","
                + "\"path\":\"/legacy.do\",\"handler\":\"" + ParameterizableViewController.class.getName() + "\"}");
    }
}
