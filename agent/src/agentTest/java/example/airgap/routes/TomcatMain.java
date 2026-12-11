package example.airgap.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.util.Collections;
import javax.servlet.http.HttpServlet;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.Wrapper;
import org.apache.catalina.startup.Tomcat;

// An embedded Tomcat with no connector, so it opens no port: one servlet mapped as web.xml would map it, started with
// the context, and one an initializer adds in code. Run under the agent to show both servlets' routes are kept.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own temporary folder")
public final class TomcatMain {

    private TomcatMain() {
    }

    /** The servlet mapped as web.xml would map it. */
    public static class Orders extends HttpServlet {
        private static final long serialVersionUID = 1L;
    }

    /** The servlet added in code. */
    public static class Reports extends HttpServlet {
        private static final long serialVersionUID = 1L;
    }

    /**
     * @param arguments the folder Tomcat works in
     * @throws LifecycleException if Tomcat can't start or stop
     */
    public static void main(final String... arguments) throws LifecycleException {
        final Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(arguments[0]);
        final Context context = tomcat.addContext("", new File(arguments[0]).getAbsolutePath());
        final Wrapper orders = Tomcat.addServlet(context, "orders", Orders.class.getName());
        orders.setLoadOnStartup(1);
        context.addServletContainerInitializer((ignoredClasses, servlets) -> {
            servlets.getServletRegistration(orders.getName()).addMapping("/orders");
            servlets.addServlet("reports", Reports.class).addMapping("/reports/*");
        }, Collections.emptySet());
        tomcat.start();
        tomcat.stop();
        tomcat.destroy();
    }
}
