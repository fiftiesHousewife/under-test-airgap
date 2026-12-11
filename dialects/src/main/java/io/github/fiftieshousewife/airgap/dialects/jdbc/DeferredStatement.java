package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

// A prepared statement H2 couldn't prepare while it could change nothing: the table it updates or deletes from had no
// rows, or what it inserts was surely nothing. Each run does nothing while that still holds, and fails with H2's own
// error once it doesn't, since the real database would have prepared it and the run would have changed rows. Its
// other calls, such as setting parameters or closing it, do nothing.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 threw when it was prepared is thrown as it is")
final class DeferredStatement {

    private final Statements statements;
    private final String sql;
    private final Exception rejected;

    DeferredStatement(final Statements statements, final String sql, final Exception rejected) {
        this.statements = statements;
        this.sql = sql;
        this.rejected = rejected;
    }

    Object of(final ClassLoader loader, final Class<?> type) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type},
                (ignoredProxy, method, ignoredArguments) -> answer(method));
    }

    private Object answer(final Method method) throws Exception {
        if (method.getName().startsWith("execute") && !statements.isNothingNow(sql)) {
            throw rejected;
        }
        return Calls.nothing(method);
    }
}
