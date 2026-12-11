package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.recorded.Reading;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

// What a stand-in's connection, statements, results and metadata answer when asked what made them or what they wrap:
// the stand-in's own connection or statement, never H2's, whose statements would pass no rule, skip or listener.
// Asked whether it wraps a type, or to unwrap to one, each answers for itself alone, as on the real database: so
// unwrap(JdbcConnection.class) throws, and a tool that tests for H2 finds none. Results and metadata are wrapped for
// this, so each of their calls goes through reflection once more.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 throws is thrown to the application as it is, as a driver would")
final class BackReferences {

    private static final Set<String> ASKED = new HashSet<>(Arrays.asList("unwrap", "isWrapperFor", "getConnection",
            "getStatement"));
    private static final String RESULT_SET = "java.sql.ResultSet";

    private final ClassLoader loader;

    BackReferences(final ClassLoader loader) {
        this.loader = loader;
    }

    private static boolean isAsked(final Method method) {
        return ASKED.contains(method.getName()) && method.getParameterCount() <= 1;
    }

    // Answers each call on a stand-in's object that asks what made it (the given maker) or what it wraps (itself
    // alone); passes every other call on
    InvocationHandler asking(final Object maker, final InvocationHandler otherwise) {
        return (proxy, method, arguments) -> {
            if (!isAsked(method)) {
                return otherwise.invoke(proxy, method, arguments);
            }
            if ("isWrapperFor".equals(method.getName())) {
                return ((Class<?>) arguments[0]).isInstance(proxy);
            }
            return "unwrap".equals(method.getName()) ? unwrapped(proxy, (Class<?>) arguments[0]) : maker;
        };
    }

    // What H2 answered, its result set wrapped so that it names the stand-in's statement as the one that made it, and
    // each call on it read (see Reading)
    Object results(final Method method, final Reading reading, final Object statement) throws ClassNotFoundException {
        final Object answer = reading.getResults();
        if (answer == null || !RESULT_SET.equals(method.getReturnType().getName())) {
            return answer;
        }
        return Proxy.newProxyInstance(loader, new Class<?>[] {Class.forName(RESULT_SET, false, loader)},
                asking(statement, (ignoredProxy, called, arguments) -> reading.after(called.getName(), arguments,
                        Calls.called(called, answer, arguments))));
    }

    // H2's metadata, named or not, wrapped so that it names the stand-in's connection as its own
    Object metadata(final Object metadata, final Object connection) throws ClassNotFoundException {
        return wrapped("java.sql.DatabaseMetaData", metadata, connection);
    }

    private Object wrapped(final String type, final Object wrapped, final Object maker) throws ClassNotFoundException {
        return Proxy.newProxyInstance(loader, new Class<?>[] {Class.forName(type, false, loader)},
                asking(maker, (ignoredProxy, method, arguments) -> Calls.called(method, wrapped, arguments)));
    }

    private Object unwrapped(final Object asked, final Class<?> type) throws Exception {
        if (type.isInstance(asked)) {
            return asked;
        }
        throw (Exception) Class.forName("java.sql.SQLException", false, loader).getConstructor(String.class)
                .newInstance("not a wrapper for " + type.getName());
    }
}
