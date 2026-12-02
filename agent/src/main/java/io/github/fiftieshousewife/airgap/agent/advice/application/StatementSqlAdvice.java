package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.jdbc.SqlRecord;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

/**
 * Copied into each JDBC connection's and statement's methods that are sent SQL ({@code prepareStatement},
 * {@code prepareCall}, {@code nativeSQL}, {@code execute}, {@code executeQuery}, {@code executeUpdate},
 * {@code executeLargeUpdate}, {@code addBatch}), so the SQL the application sends is recorded (see
 * {@link SqlRecord}).
 */
public final class StatementSqlAdvice {

    private StatementSqlAdvice() {
    }

    @Advice.OnMethodEnter
    static int enter(@Advice.This final Object sender, @Advice.Argument(0) final String sql,
            @Advice.Origin("#m") final String method) {
        return SqlRecord.entering(sender, sql, method);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final int entered, @Advice.Thrown final Throwable thrown,
            @Advice.Return(typing = Assigner.Typing.DYNAMIC) final Object returned) {
        SqlRecord.left(entered, thrown, returned);
    }
}
