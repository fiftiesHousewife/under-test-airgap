package io.github.fiftieshousewife.airgap.agent.start;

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

import io.github.fiftieshousewife.airgap.agent.advice.application.BindAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.BindNullAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.BindObjectAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.ColumnReadAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.PreparedQueryAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.StatementSqlAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.matcher.ElementMatcher;

// Hooks in the application's JDBC classes, for recording the SQL it sends (see SqlRecord), the columns it reads from
// the results by name, and the setters its bound values are set by (see SqlResults): each connection's and
// statement's methods that are sent SQL; each prepared statement's executeQuery() and its public setters by a
// placeholder's position (setNull's SQL type and setObject's value's class too, never a value); and each result set's
// public getters by a column's name, not a driver's own. The agent's own classes, interfaces and generated proxies
// are left alone.
final class SqlHooks {

    private SqlHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice sql = Advice.to(StatementSqlAdvice.class, adviceFiles);
        final Advice column = Advice.to(ColumnReadAdvice.class, adviceFiles);
        return withPreparedStatements(builder
                .type(jdbc("java.sql.Connection").or(jdbc("java.sql.Statement")))
                .transform((type, description, loader, module, domain) -> type.visit(sql.on(namedOneOf(
                        "prepareStatement", "prepareCall", "nativeSQL", "execute", "executeQuery", "executeUpdate",
                        "executeLargeUpdate", "addBatch").and(takesArgument(0, String.class)).and(not(isAbstract())))))
                .type(jdbc("java.sql.ResultSet"))
                .transform((type, description, loader, module, domain) -> type.visit(column.on(nameStartsWith("get")
                        .and(isPublic()).and(takesArguments(1)).and(takesArgument(0, String.class))
                        .and(not(isAbstract()))))), adviceFiles);
    }

    private static AgentBuilder withPreparedStatements(final AgentBuilder builder,
            final ClassFileLocator adviceFiles) {
        final Advice query = Advice.to(PreparedQueryAdvice.class, adviceFiles);
        final Advice bind = Advice.to(BindAdvice.class, adviceFiles);
        final Advice bindNull = Advice.to(BindNullAdvice.class, adviceFiles);
        final Advice bindObject = Advice.to(BindObjectAdvice.class, adviceFiles);
        return builder.type(jdbc("java.sql.PreparedStatement"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(query.on(named("executeQuery").and(takesArguments(0)).and(not(isAbstract()))))
                        .visit(bind.on(setter(not(namedOneOf("setNull", "setObject")))))
                        .visit(bindNull.on(setter(named("setNull").and(takesArgument(1, int.class)))))
                        .visit(bindObject.on(setter(named("setObject")))));
    }

    // A prepared statement's public setter by a placeholder's position, such as setInt(int, int)
    private static ElementMatcher.Junction<MethodDescription> setter(final ElementMatcher<MethodDescription> which) {
        return nameStartsWith("set").and(which).and(isPublic()).and(takesArgument(0, int.class))
                .and(takesArguments(2).or(takesArguments(3))).and(not(isAbstract()));
    }

    private static ElementMatcher.Junction<TypeDescription> jdbc(final String type) {
        return hasSuperType(named(type)).and(not(isInterface()))
                .and(not(nameStartsWith("io.github.fiftieshousewife.airgap.")))
                .and(not(nameStartsWith("com.sun.proxy."))).and(not(nameStartsWith("jdk.proxy")));
    }
}
