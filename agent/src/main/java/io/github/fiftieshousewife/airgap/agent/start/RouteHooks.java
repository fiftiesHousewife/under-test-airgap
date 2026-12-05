package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.SpringRoutesAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;

// Hooks where a web framework's registry of routes is complete, for the local-start loop's explorer (see
// RegisteredRoutes): Spring MVC's DispatcherServlet.onRefresh, which ends with its handler mappings made.
final class RouteHooks {

    private RouteHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice spring = Advice.to(SpringRoutesAdvice.class, adviceFiles);
        return builder.type(named("org.springframework.web.servlet.DispatcherServlet"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(spring.on(named("onRefresh").and(takesArguments(1)))));
    }
}
