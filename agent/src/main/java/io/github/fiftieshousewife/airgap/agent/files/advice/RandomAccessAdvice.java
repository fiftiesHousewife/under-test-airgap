package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import net.bytebuddy.asm.Advice;

/** Copied into the start of {@code RandomAccessFile}'s private {@code open}, which all its constructors reach. */
public final class RandomAccessAdvice {

    private RandomAccessAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.Argument(0) final String name, @Advice.Argument(1) final int mode) {
        return FileGate.randomAccess(name, mode);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}

