package io.github.fiftieshousewife.airgap.agent;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isAbstract;
import static net.bytebuddy.matcher.ElementMatchers.isInterface;
import static net.bytebuddy.matcher.ElementMatchers.isPublic;
import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.ColumnReadAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.PreparedQueryAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.StatementSqlAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.matcher.ElementMatcher;

// Hooks in the application's JDBC classes, for recording the SQL it sends (see SqlRecord) and the columns it reads
// from the results by name (see SqlResults): each connection's and statement's methods that are sent SQL; each
// prepared statement's executeQuery(); and each result set's public getters by a column's name, not a driver's own. The agent's own classes,
// interfaces and generated proxies are left alone.
final class SqlHooks {

    private SqlHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice sql = Advice.to(StatementSqlAdvice.class, adviceFiles);
        final Advice query = Advice.to(PreparedQueryAdvice.class, adviceFiles);
        final Advice column = Advice.to(ColumnReadAdvice.class, adviceFiles);
        return builder
                .type(jdbc("java.sql.Connection").or(jdbc("java.sql.Statement")))
                .transform((type, description, loader, module, domain) -> type.visit(sql.on(namedOneOf(
                        "prepareStatement", "prepareCall", "nativeSQL", "execute", "executeQuery", "executeUpdate",
                        "executeLargeUpdate", "addBatch").and(takesArgument(0, String.class)).and(not(isAbstract())))))
                .type(jdbc("java.sql.PreparedStatement"))
                .transform((type, description, loader, module, domain) -> type.visit(query.on(
                        named("executeQuery").and(takesArguments(0)).and(not(isAbstract())))))
                .type(jdbc("java.sql.ResultSet"))
                .transform((type, description, loader, module, domain) -> type.visit(column.on(nameStartsWith("get")
                        .and(isPublic()).and(takesArguments(1)).and(takesArgument(0, String.class))
                        .and(not(isAbstract())))));
    }

    private static ElementMatcher.Junction<TypeDescription> jdbc(final String type) {
        return hasSuperType(named(type)).and(not(isInterface()))
                .and(not(nameStartsWith("io.github.fiftieshousewife.airgap.")))
                .and(not(nameStartsWith("com.sun.proxy."))).and(not(nameStartsWith("jdk.proxy")));
    }
}
