package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.readonly.ReadOnlyThreads;
import net.bytebuddy.asm.Advice;

/**
 * Copied into each JDBC connection's and statement's methods that send SQL ({@code prepareStatement},
 * {@code prepareCall}, {@code execute}, {@code executeQuery}, {@code executeUpdate}, {@code executeLargeUpdate},
 * {@code addBatch}), so a thread that may only read is blocked from sending a statement that could change rows (see
 * {@link ReadOnlyThreads}).
 */
public final class WriteBlockAdvice {

    private WriteBlockAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final String sql) {
        ReadOnlyThreads.check(sql);
    }
}
