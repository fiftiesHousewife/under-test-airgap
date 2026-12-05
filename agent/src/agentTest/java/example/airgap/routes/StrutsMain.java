package example.airgap.routes;

import com.opensymphony.xwork2.ActionSupport;
import java.util.Collections;
import org.apache.struts2.dispatcher.Dispatcher;
import org.springframework.mock.web.MockServletContext;

// Struts 2 started as its filter starts it, on Spring's mock servlet context, with one action whose wildcard name
// stands for its methods: run under the agent to show its routes are kept.
public final class StrutsMain {

    private StrutsMain() {
    }

    /** The shop's one action. */
    public static class Orders extends ActionSupport {
        private static final long serialVersionUID = 1L;

        /** @return the result's name */
        public String search() {
            return SUCCESS;
        }
    }

    /** @param arguments none */
    public static void main(final String... arguments) {
        final Dispatcher dispatcher = new Dispatcher(new MockServletContext(),
                Collections.singletonMap("config", "struts-default.xml,shop-struts.xml"));
        dispatcher.init();
        dispatcher.cleanup();
    }
}
