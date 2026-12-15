package example.airgap.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import javax.servlet.ServletException;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionServlet;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

// Struts 1's ActionServlet started as a container starts it, on Spring's mock servlet context with a web.xml that maps
// it to *.do, and one action: run under the agent to show its routes are kept.
public final class Struts1Main {

    private Struts1Main() {
    }

    /** The shop's one action. */
    @SuppressFBWarnings(value = "STRUTS1_ENDPOINT", justification = "A test action no request ever reaches")
    public static class Search extends Action {
    }

    /**
     * @param arguments none
     * @throws ServletException if the servlet can't start
     */
    public static void main(final String... arguments) throws ServletException {
        final ActionServlet servlet = new ActionServlet();
        servlet.init(new MockServletConfig(new MockServletContext("classpath:shop-struts1"), "action"));
        servlet.destroy();
    }
}
