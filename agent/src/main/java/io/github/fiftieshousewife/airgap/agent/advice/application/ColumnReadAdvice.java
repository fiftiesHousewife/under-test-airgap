package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlResults;
import net.bytebuddy.asm.Advice;

/**
 * Copied into each JDBC result set's getters that read a column by its name ({@code getString(String)} and the like),
 * so the columns the application reads are recorded against the statement whose results they are (see
 * {@link SqlResults}).
 */
public final class ColumnReadAdvice {

    private ColumnReadAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object results, @Advice.Argument(0) final String column,
            @Advice.Origin("#m") final String getter) {
        SqlResults.read(results, column, getter);
    }
}
