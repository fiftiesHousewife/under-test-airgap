package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;

import example.airgap.routes.ShopMain;
import example.airgap.routes.Struts1Main;
import example.airgap.routes.StrutsMain;
import example.airgap.routes.TomcatMain;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// With the agent attached in a local start, the routes an application registers are kept beside the report: a Spring
// MVC DispatcherServlet's once it has started, every servlet a container has, mapped or added in code, once one
// servlet has started, Struts 2's actions once its configuration is built, and Struts 1's once its ActionServlet has
// started.
class RegisteredRoutesTest {

    private static List<String> routesKept(final Path folder, final Class<?> program, final String... arguments)
            throws IOException, InterruptedException {
        final String agent = System.getProperty("airgap.test.agent");
        final List<String> command = new ArrayList<>(Arrays.asList(JavaRuns.java(), "-Xbootclasspath/a:" + agent,
                "-javaagent:" + agent + "=report=" + folder.resolve("calls.jsonl") + ";run=local-start;root=" + folder,
                "-cp", System.getProperty("java.class.path"), program.getName()));
        command.addAll(Arrays.asList(arguments));
        JavaRuns.run(command.toArray(new String[0]));
        return Files.readAllLines(folder.resolve("calls-routes.jsonl"), StandardCharsets.UTF_8);
    }

    @Test
    void keepsADispatcherServletsRoutes(@TempDir final Path folder) throws IOException, InterruptedException {
        assertThat(routesKept(folder, ShopMain.class)).containsExactly("{\"framework\":\"spring-mvc\",\"method\":"
                + "\"GET\",\"path\":\"/orders/search\",\"fields\":[\"customer\"],\"handler\":\""
                + ShopMain.Orders.class.getName() + ".search\"}");
    }

    @Test
    void keepsEveryServletAContainerHas(@TempDir final Path folder) throws IOException, InterruptedException {
        assertThat(routesKept(folder, TomcatMain.class, folder.resolve("tomcat").toString())).containsExactly(
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/orders\",\"handler\":\""
                        + TomcatMain.Orders.class.getName() + "\"}",
                "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"/reports/*\",\"handler\":\""
                        + TomcatMain.Reports.class.getName() + "\"}");
    }

    @Test
    void keepsStrutsActions(@TempDir final Path folder) throws IOException, InterruptedException {
        assertThat(routesKept(folder, StrutsMain.class)).containsExactly("{\"framework\":\"struts2\",\"method\":"
                + "\"*\",\"path\":\"/orders_search.action\",\"handler\":\"" + StrutsMain.Orders.class.getName()
                + ".search\"}");
    }

    @Test
    void keepsStruts1Actions(@TempDir final Path folder) throws IOException, InterruptedException {
        assertThat(routesKept(folder, Struts1Main.class)).containsExactly("{\"framework\":\"struts1\",\"method\":"
                + "\"*\",\"path\":\"/search.do\","
                + "\"handler\":\"" + Struts1Main.Search.class.getName() + ".execute\"}");
    }
}
