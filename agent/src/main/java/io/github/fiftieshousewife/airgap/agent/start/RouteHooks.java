package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isInterface;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.ExceptionCaughtAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RequestServedAdvice;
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
// and the end of Struts 1's ActionServlet.init(), by which time each module is configured. And where a request is
// served, so the statements run on its thread are marked as its own and the exceptions it meets are kept:
// HttpServlet.service, in every container, and Tomcat's filter chain, whose filters, such as a login's, run before it;
// and where a framework turns an exception into a response: a JAX-RS ExceptionMapper and Spring MVC's
// DispatcherServlet.processHandlerException.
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

    static AgentBuilder served(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice served = Advice.to(RequestServedAdvice.class, adviceFiles);
        final Advice caught = Advice.to(ExceptionCaughtAdvice.class, adviceFiles);
        return builder.type(hasSuperType(namedOneOf("javax.ws.rs.ext.ExceptionMapper",
                        "jakarta.ws.rs.ext.ExceptionMapper")).and(not(isInterface())))
                .transform((type, description, loader, module, domain) -> type
                        .visit(caught.on(named("toResponse").and(takesArguments(1)))))
                .type(named("org.springframework.web.servlet.DispatcherServlet"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(caught.on(named("processHandlerException").and(takesArguments(4)))))
                .type(named("javax.servlet.http.HttpServlet").or(named("jakarta.servlet.http.HttpServlet")))
                .transform((type, description, loader, module, domain) -> type
                        .visit(served.on(named("service").and(takesArguments(2)))))
                .type(named("org.apache.catalina.core.ApplicationFilterChain"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(served.on(named("doFilter").and(takesArguments(2)))));
    }
}
