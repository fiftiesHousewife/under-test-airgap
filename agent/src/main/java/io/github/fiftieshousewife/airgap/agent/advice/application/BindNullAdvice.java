package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlResults;
import net.bytebuddy.asm.Advice;

/**
 * Copied into each JDBC prepared statement's {@code setNull}, so the SQL type a placeholder is set to null as is
 * recorded against the statement (see {@link SqlResults}).
 */
public final class BindNullAdvice {

    private BindNullAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object statement, @Advice.Argument(0) final int position,
            @Advice.Argument(1) final int sqlType) {
        SqlResults.boundNull(statement, position, sqlType);
    }
}
