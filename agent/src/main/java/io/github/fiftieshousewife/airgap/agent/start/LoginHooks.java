package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isAbstract;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.SpringPasswordAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;

// Spring Security's password check, hooked only when the agent is told passwords=any, and then skipped: in
// DaoAuthenticationProvider from Spring Security 3, and in its older package before that, and in each subclass that
// checks the password its own way, such as one that also checks a temporary password has expired.
final class LoginHooks {

    private LoginHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice password = Advice.to(SpringPasswordAdvice.class, adviceFiles);
        return builder.type(hasSuperType(namedOneOf(
                        "org.springframework.security.authentication.dao.DaoAuthenticationProvider",
                        "org.springframework.security.providers.dao.DaoAuthenticationProvider")))
                .transform((type, description, loader, module, domain) -> type.visit(password.on(
                        named("additionalAuthenticationChecks").and(takesArguments(2)).and(not(isAbstract())))));
    }
}
