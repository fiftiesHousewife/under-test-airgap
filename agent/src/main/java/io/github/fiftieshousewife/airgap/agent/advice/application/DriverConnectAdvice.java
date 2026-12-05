package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.JdbcRedirects;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Properties;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

/**
 * Copied into each JDBC driver's {@code connect}, which every connection passes, through {@code DriverManager} or a
 * pool: under the local-start loop, a URL to a system's host and port gets its stand-in's connection instead, and the
 * driver's own code is skipped.
 */
@SuppressFBWarnings(value = {"DLS_DEAD_LOCAL_STORE", "IP_PARAMETER_IS_DEAD_BUT_OVERWRITTEN", "UC_USELESS_VOID_METHOD"},
        justification = "Byte Buddy copies this into the driver, where assigning the parameter sets the return value")
public final class DriverConnectAdvice {

    private DriverConnectAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static Object enter(@Advice.This final Object driver, @Advice.Argument(0) final String url,
            @Advice.Argument(1) final Properties info) throws Exception {
        return JdbcRedirects.connect(driver, url, info);
    }

    @Advice.OnMethodExit
    @SuppressWarnings("PMD.UnusedAssignment")
    static void exit(@Advice.Enter final Object standIn,
            @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object connection) {
        if (standIn != null) {
            connection = standIn;
        }
    }
}
