package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import net.bytebuddy.asm.Advice;

/** Copied into the start of {@code FileOutputStream}'s private {@code open}, which all its constructors reach. */
public final class FileStreamAdvice {

    private FileStreamAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.Argument(0) final String name, @Advice.Argument(1) final boolean append) {
        return FileGate.open(name, append);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}

