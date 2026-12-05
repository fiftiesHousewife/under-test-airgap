package io.github.fiftieshousewife.airgap.agent.advice.application;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.jdbc.JdbcRedirects;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

/**
 * Copied into each known vendor data source's {@code getConnection}, which reaches the network past its driver's
 * {@code connect}: under the local-start loop, a data source set to a system's host and port gets its stand-in's
 * connection instead, and the vendor's own code is skipped.
 */
@SuppressFBWarnings(value = {"DLS_DEAD_LOCAL_STORE", "UC_USELESS_VOID_METHOD"},
        justification = "Byte Buddy copies this into the data source, where assigning the parameter sets the result")
public final class DataSourceConnectAdvice {

    private DataSourceConnectAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static Object enter(@Advice.This final Object source) throws Exception {
        return JdbcRedirects.connectThrough(source);
    }

    // The stand-in's connection in place of the data source's own, where there is one
    @Advice.OnMethodExit
    @SuppressWarnings("PMD.UnusedAssignment")
    static void exit(@Advice.Enter final Object standIn,
            @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object connection) {
        connection = standIn == null ? connection : standIn;
    }
}
