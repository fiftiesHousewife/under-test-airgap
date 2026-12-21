package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.isAbstract;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;

import io.github.fiftieshousewife.airgap.agent.advice.application.WriteBlockAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;

// Hooks in each JDBC connection's and statement's methods that send SQL, so a thread that may only read, the
// explorer's solve's, can't change rows (see ReadOnlyThreads). On every other thread the hook does nothing
final class WriteBlockHooks {

    private WriteBlockHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice block = Advice.to(WriteBlockAdvice.class, adviceFiles);
        return builder.type(SqlHooks.jdbc("java.sql.Connection").or(SqlHooks.jdbc("java.sql.Statement")))
                .transform(Visits.of(block.on(namedOneOf("prepareStatement", "prepareCall", "execute",
                        "executeQuery", "executeUpdate", "executeLargeUpdate", "addBatch")
                        .and(takesArgument(0, String.class)).and(not(isAbstract())))));
    }
}
