package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlResults;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

/**
 * Copied into each JDBC prepared statement's {@code executeQuery()}, so the result set it answers is noted against the
 * statement it came from (see {@link SqlResults}).
 */
public final class PreparedQueryAdvice {

    private PreparedQueryAdvice() {
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.This final Object statement,
            @Advice.Return(typing = Assigner.Typing.DYNAMIC) final Object results) {
        SqlResults.ranQuery(statement, results);
    }
}
