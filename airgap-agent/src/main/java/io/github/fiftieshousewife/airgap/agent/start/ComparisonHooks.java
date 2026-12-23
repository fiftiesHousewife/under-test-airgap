package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.isInterface;
import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;
import static net.bytebuddy.matcher.ElementMatchers.none;
import static net.bytebuddy.matcher.ElementMatchers.not;

import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.comparisons.ComparisonProbes;
import io.github.fiftieshousewife.airgap.agent.comparisons.Comparisons;
import java.lang.instrument.Instrumentation;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;

// In a test bench run, rewrites the application's own classes, those in the project's packages, as each loads, so each
// comparison they make is kept for the explorer; one with no class file is left as it is. A builder of its own, with
// no retransformation and no listener, so a class it can't rewrite loads as it is and the self-check, which is about
// the hooks, never hears of it
final class ComparisonHooks {

    private ComparisonHooks() {
    }

    static void install(final Instrumentation instrumentation, final Settings settings) {
        if (!Comparisons.isOpen() || settings.getProject().isEmpty()) {
            return;
        }
        final ElementMatcher.Junction<TypeDescription> own = own(settings);
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(new TypeCaches())
                .ignore(nameStartsWith("io.github.fiftieshousewife.airgap."))
                .type(new WithClassFiles(own.and(not(isInterface()))))
                .transform(Visits.of(new AsmVisitorWrapper.ForDeclaredMethods()
                        .invokable(ElementMatchers.any(), new ComparisonProbes())))
                .installOn(instrumentation);
    }

    private static ElementMatcher.Junction<TypeDescription> own(final Settings settings) {
        ElementMatcher.Junction<TypeDescription> own = none();
        for (final String prefix : settings.getProject()) {
            own = own.or(nameStartsWith(prefix));
        }
        return own;
    }
}
