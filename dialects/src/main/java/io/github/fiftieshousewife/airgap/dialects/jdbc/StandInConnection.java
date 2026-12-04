package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

// A stand-in connection as the application sees it: its metadata names the database it stands in for, when the
// dialect gives one, so tools that write SQL for the database they find write that database's; every statement, given
// to the connection or to a statement it made, passes through Statements first, a skipped one doing nothing, one H2
// rejects tried once more as the rules for that error rewrite it, and one H2 ran told to the rules; a statement a skip
// finds as it is prepared does nothing when run, while one prepared on a table with no rows goes to H2 all the same,
// deferred only if H2 rejects it (see DeferredStatement); each is told to a StatementListener as it was sent; a call
// to a procedure the dialect's stubs answer is the stand-in's own (see StubbedCalls); statements are made scrollable
// where the dialect says; nothing it hands out leads back to H2's own connection (see BackReferences). Built with the
// application's own JDBC interfaces.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 throws is thrown to the application as it is, as a driver would")
final class StandInConnection {

    private static final Object[] SKIP = new Object[0];

    private final ClassLoader loader;
    private final Dialect dialect;
    private final Statements statements;
    private final BackReferences backs;
    private final StubbedCalls stubbed;
    private ListenedCall listened;
    private DriverName driver = DriverName.NONE;
    private Object self;

    StandInConnection(final ClassLoader loader, final Dialect dialect, final Statements statements) {
        this.loader = loader;
        this.dialect = dialect;
        this.statements = statements;
        this.backs = new BackReferences(loader);
        this.stubbed = new StubbedCalls(loader, dialect.getStubs(), backs);
        this.listened = new ListenedCall(StatementListener.NONE, dialect.getName());
    }

    StandInConnection listeningTo(final StatementListener listener) {
        this.listened = new ListenedCall(listener, dialect.getName());
        return this;
    }

    StandInConnection drivenBy(final DriverName named) {
        this.driver = named;
        return this;
    }

    Object of(final Object connection) throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.Connection", false, loader);
        self = Proxy.newProxyInstance(loader, new Class<?>[] {type},
                backs.asking(null, (proxy, method, arguments) -> listened.call(method, arguments,
                        () -> answer(connection, method, arguments))));
        stubbed.madeBy(self);
        return self;
    }

    private Object answer(final Object connection, final Method method, final Object[] arguments) throws Exception {
        final Object call = stubbed.prepared(method, arguments, connection);
        if (call != null) {
            return call;
        }
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return Calls.makesStatements(method) ? Calls.doingNothing(loader, method.getReturnType()) : null;
        }
        return made(method, arguments, retried(method, connection, given));
    }

    // What the connection answered, named as the database it stands in for, or a statement passing on the rules
    private Object made(final Method method, final Object[] arguments, final Object answer)
            throws ClassNotFoundException {
        if ("getMetaData".equals(method.getName())) {
            return backs.metadata(new Metadata(dialect, driver).naming(answer, loader), self);
        }
        return Calls.makesStatements(method)
                ? statement(answer, method.getReturnType(), listened.preparedAs(ListenedCall.sqlOf(arguments)))
                : answer;
    }

    private Object statement(final Object statement, final Class<?> type, final ListenedCall own) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type},
                backs.asking(self, (proxy, method, arguments) -> backs.results(method, own.call(method,
                        arguments, () -> run(statement, method, arguments)), proxy)));
    }

    // A statement's call, its SQL through the rules; once H2 has run SQL, the rules are told it ran
    private Object run(final Object statement, final Method method, final Object[] arguments) throws Exception {
        final Object[] given = rewritten(method, arguments);
        if (given == SKIP) {
            return Calls.nothing(method);
        }
        final Object answer = retried(method, statement, given);
        if (method.getName().startsWith("execute")) {
            statements.ran(ListenedCall.sqlOf(given));
        }
        return answer;
    }

    // The arguments with a method's SQL, its first argument, rewritten; SKIP if the SQL is skipped
    private Object[] rewritten(final Method method, final Object[] arguments) throws Exception {
        final String sql = ListenedCall.sqlGiven(method, arguments);
        if (sql == null) {
            return arguments;
        }
        final String applied = Calls.makesStatements(method) ? statements.applyRules(sql) : statements.apply(sql);
        return applied == null ? SKIP : Calls.with(arguments, applied);
    }

    // The call, made scrollable where the dialect says, its SQL tried again as the rules for H2's error rewrite it
    private Object retried(final Method method, final Object on, final Object[] arguments) throws Exception {
        try {
            return attempt(method, on, arguments);
        } catch (Exception rejected) {
            final String sql = ListenedCall.sqlOf(arguments);
            if (sql != null && statements.isNoOpAfterAll(sql)) {
                return noOp(method, sql, rejected);
            }
            final Object[] again = again(arguments, sql, rejected);
            if (again == null) {
                throw rejected;
            }
            return attempt(method, on, again);
        }
    }

    private Object attempt(final Method method, final Object on, final Object[] arguments) throws Exception {
        return Calls.scrolls(dialect.isScrollingResults(), method) ? Calls.scrollable(on, method.getName(), arguments)
                : Calls.called(method, on, arguments);
    }

    // What a statement that changes nothing as the database is answers: a statement deferred until it would change
    // something, or nothing
    private Object noOp(final Method method, final String sql, final Exception rejected) {
        return Calls.makesStatements(method)
                ? new DeferredStatement(statements, sql, rejected).of(loader, method.getReturnType())
                : Calls.nothing(method);
    }

    // The arguments with the SQL rewritten by the rules for the error H2 gave; null if none changes it
    private Object[] again(final Object[] arguments, final String sql, final Exception rejected) {
        final String rewritten = sql == null ? null : statements.afterError(Errors.codeOf(rejected), sql);
        return rewritten == null ? null : Calls.with(arguments, rewritten);
    }
}
