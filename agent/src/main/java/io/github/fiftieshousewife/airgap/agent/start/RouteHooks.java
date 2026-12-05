package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.ServletRoutesAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.SpringRoutesAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.Struts1RoutesAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.StrutsRoutesAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;

// Hooks where a web framework's registry of routes is complete, for the local-start loop's explorer (see
// RegisteredRoutes): Spring MVC's DispatcherServlet.onRefresh, which ends with its handler mappings made, and
// GenericServlet.init(ServletConfig), javax and jakarta, by which time the container has every servlet registered; and
// the end of Struts 2's and WebWork's DefaultConfiguration.rebuildRuntimeConfiguration, which makes the actions' list;
// and the end of Struts 1's ActionServlet.init(), by which time each module is configured.
final class RouteHooks {

    private RouteHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice spring = Advice.to(SpringRoutesAdvice.class, adviceFiles);
        final Advice servlets = Advice.to(ServletRoutesAdvice.class, adviceFiles);
        final Advice struts = Advice.to(StrutsRoutesAdvice.class, adviceFiles);
        final Advice struts1 = Advice.to(Struts1RoutesAdvice.class, adviceFiles);
        return builder.type(named("org.springframework.web.servlet.DispatcherServlet"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(spring.on(named("onRefresh").and(takesArguments(1)))))
                .type(named("javax.servlet.GenericServlet").or(named("jakarta.servlet.GenericServlet")))
                .transform((type, description, loader, module, domain) -> type
                        .visit(servlets.on(named("init").and(takesArguments(1)))))
                .type(namedOneOf("com.opensymphony.xwork2.config.impl.DefaultConfiguration",
                        "org.apache.struts2.config.impl.DefaultConfiguration",
                        "com.opensymphony.xwork.config.impl.DefaultConfiguration"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(struts.on(named("rebuildRuntimeConfiguration").and(takesArguments(0)))))
                .type(named("org.apache.struts.action.ActionServlet"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(struts1.on(named("init").and(takesArguments(0)))));
    }
}
