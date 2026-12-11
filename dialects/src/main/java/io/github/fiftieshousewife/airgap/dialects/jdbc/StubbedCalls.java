package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.calls.CallBlock;
import io.github.fiftieshousewife.airgap.dialects.calls.CallText;
import io.github.fiftieshousewife.airgap.dialects.calls.Stub;
import io.github.fiftieshousewife.airgap.dialects.calls.StubbedBlock;
import io.github.fiftieshousewife.airgap.dialects.calls.StubbedCall;
import io.github.fiftieshousewife.airgap.dialects.calls.StubbedDatabase;
import io.github.fiftieshousewife.airgap.dialects.calls.Stubs;
import io.github.fiftieshousewife.airgap.dialects.recorded.Reading;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

// The calls the dialect's stubs answer: prepareCall or prepareStatement with a call to a procedure with a stub, in any
// form CallText reads, or an Oracle block of several (see CallBlock), is made as the stand-in's own callable statement
// (see StubbedCall, StubbedBlock), never prepared on H2, which has no such procedure; its rows are made on H2's
// connection, and its result sets, like its statement, lead back only to the stand-in's own (see BackReferences). Any
// other call goes to H2.
final class StubbedCalls {

    private static final List<String> PREPARING = Arrays.asList("prepareCall", "prepareStatement");

    private final ClassLoader loader;
    private final Stubs stubs;
    private final BackReferences backs;
    private Object maker;

    StubbedCalls(final ClassLoader loader, final Stubs stubs, final BackReferences backs) {
        this.loader = loader;
        this.stubs = stubs;
        this.backs = backs;
    }

    // The stand-in's connection, which makes each stubbed call
    StubbedCalls madeBy(final Object connection) {
        this.maker = connection;
        return this;
    }

    // The stand-in's own callable statement for a call a stub answers, its rows made on H2 as part of the call, as
    // the listener is told it; null for any other call
    Object prepared(final Method method, final Object[] arguments, final OnH2 h2) throws ClassNotFoundException {
        final CallText call = callOf(method, arguments);
        if (call == null) {
            return block(method, arguments, h2);
        }
        final StubbedCall stubbed = new StubbedCall(stubOf(call), call, databaseFor(h2, arguments));
        return statement(method, (proxy, called, given) -> backs.results(called,
                Reading.unread(stubbed.answer(called.getName(), called.getReturnType(), given)), proxy));
    }

    // The stand-in's own statement for an Oracle block of several calls, each answered by its stub; null for any
    // other SQL
    private Object block(final Method method, final Object[] arguments, final OnH2 h2) {
        final CallBlock block = PREPARING.contains(method.getName()) && arguments != null
                ? CallBlock.of(String.valueOf(arguments[0])) : null;
        if (block == null) {
            return null;
        }
        final StubbedBlock stubbed = new StubbedBlock(block, block.getCalls().stream().map(this::stubOf)
                .collect(Collectors.toList()), databaseFor(h2, arguments));
        return statement(method, (ignoredProxy, called, given) -> stubbed.answer(called.getName(), given));
    }

    // The stand-in's own statement of the type the preparing method returns, answered by the handler
    private Object statement(final Method preparing, final InvocationHandler answering) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {preparing.getReturnType()},
                backs.asking(maker, answering));
    }

    private StubbedDatabase databaseFor(final OnH2 h2, final Object[] arguments) {
        return new Database(h2, ListenedCall.sqlOf(arguments));
    }

    // The call's stub; one with no cases where the stand-in has none, so the call fails naming it
    private Stub stubOf(final CallText call) {
        final Stub kept = stubs.of(call.getProcedure());
        return kept == null ? Stub.none(call.getProcedure()) : kept;
    }

    // The call prepareCall or prepareStatement was given; null for any other method or SQL
    private CallText callOf(final Method method, final Object[] arguments) {
        return PREPARING.contains(method.getName()) && arguments != null
                ? CallText.of(String.valueOf(arguments[0])) : null;
    }

    // H2's connection, and how the stand-in's statements are told to its listener
    static final class OnH2 {

        private final Object connection;
        private final ListenedCall told;

        OnH2(final Object connection, final ListenedCall told) {
            this.connection = connection;
            this.told = told;
        }
    }

    // H2's connection making a stub's rows, and the exceptions of the application's own JDBC
    private final class Database implements StubbedDatabase {

        private final OnH2 h2;
        private final String call;

        Database(final OnH2 h2, final String call) {
            this.h2 = h2;
            this.call = call;
        }

        @Override
        public Object query(final String sql) throws Exception {
            return h2.told.told(call, "execute", () -> {
                final Object statement = Calls.call(h2.connection, "createStatement");
                Calls.call(statement, "closeOnCompletion");
                return Calls.call(statement, "executeQuery", sql);
            });
        }

        @Override
        public Object bound(final Object parameter, final String setter) {
            if (parameter instanceof Integer) {
                h2.told.bound(call, (Integer) parameter, setter);
            }
            return null;
        }

        @Override
        public void close(final Object results) throws Exception {
            Calls.call(results, "close");
        }

        @Override
        public Exception error(final int code, final String message) throws Exception {
            return (Exception) Class.forName("java.sql.SQLException", true, loader)
                    .getConstructor(String.class, String.class, int.class).newInstance(message, "HY000", code);
        }

        @Override
        public Exception unsupported(final String what) throws Exception {
            return (Exception) Class.forName("java.sql.SQLFeatureNotSupportedException", true, loader)
                    .getConstructor(String.class).newInstance("airgap: " + what);
        }
    }
}
