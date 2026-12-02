package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlResults;
import net.bytebuddy.asm.Advice;

/**
 * Copied into each JDBC prepared statement's {@code setObject}, so the class of the value bound to a placeholder is
 * recorded against the statement, never the value (see {@link SqlResults}).
 */
public final class BindObjectAdvice {

    private BindObjectAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object statement, @Advice.Argument(0) final int position,
            @Advice.Argument(1) final Object value) {
        SqlResults.boundObject(statement, position, value);
    }
}
