package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.SecureStreamGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the start of a secure directory stream's {@code move(from, toStream, to)}, from its folder to another
 * stream's.
 */
public final class SecureMoveAdvice {

    private SecureMoveAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.This final Object stream, @Advice.AllArguments final Object[] arguments) {
        return SecureStreamGate.secureMove(stream, arguments);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}

