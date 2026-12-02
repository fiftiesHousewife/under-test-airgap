package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlResults;
import net.bytebuddy.asm.Advice;

/**
 * Copied into each JDBC prepared statement's setters by a placeholder's position ({@code setInt(int, int)} and the
 * like), so the setter each placeholder's value is bound by is recorded against the statement, never the value (see
 * {@link SqlResults}).
 */
public final class BindAdvice {

    private BindAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object statement, @Advice.Argument(0) final int position,
            @Advice.Origin("#m") final String setter) {
        SqlResults.bound(statement, position, setter);
    }
}
