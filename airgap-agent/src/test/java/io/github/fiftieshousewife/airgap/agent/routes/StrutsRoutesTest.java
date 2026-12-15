package io.github.fiftieshousewife.airgap.agent.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.struts2.dispatcher.Dispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockServletContext;

// Struts 2's actions, as its configuration lists them once Struts has started: each by namespace, name and the first
// action extension, a Spring bean's id resolved by the object factory, a wildcard name whose method is {1} expanded
// into each action method, its fields the action's own setters and a ModelDriven action's model's, and any other
// wildcard kept as written.
class StrutsRoutesTest {

    private static List<String> lines() {
        final Dispatcher dispatcher = new Dispatcher(new MockServletContext(),
                Collections.singletonMap("config", "struts-default.xml,routes-struts.xml"));
        try {
            dispatcher.init();
            return StrutsRoutes.of(dispatcher.getConfigurationManager().getConfiguration()).stream()
                    .map(Route::line).collect(Collectors.toList());
        } finally {
            dispatcher.cleanup();
        }
    }

    @Test
    void listsEachActionWithItsWildcardsExpanded() {
        final String action = OrderAction.class.getName();
        final String fields = "\"fields\":[\"customer\",\"id\"],";
        assertThat(lines()).containsExactlyInAnyOrder(
                "{\"framework\":\"struts2\",\"method\":\"*\",\"path\":\"/shop/orderAction_cancel.do\"," + fields
                        + "\"handler\":\"" + action + ".cancel\"}",
                "{\"framework\":\"struts2\",\"method\":\"*\",\"path\":\"/shop/orderAction_list.do\"," + fields
                        + "\"handler\":\"" + action + ".list\"}",
                "{\"framework\":\"struts2\",\"method\":\"*\",\"path\":\"/shop/page_*_*.do\","
                        + "\"handler\":\"com.opensymphony.xwork2.ActionSupport\"}",
                "{\"framework\":\"struts2\",\"method\":\"*\",\"path\":\"/shop/home.do\"," + fields
                        + "\"handler\":\"" + action + ".list\"}",
                "{\"framework\":\"struts2\",\"method\":\"*\",\"path\":\"/shop/staff_save.do\","
                        + "\"fields\":[\"page\",\"product\",\"quantity\"],\"handler\":\""
                        + StaffAction.class.getName() + ".save\"}");
    }
}
