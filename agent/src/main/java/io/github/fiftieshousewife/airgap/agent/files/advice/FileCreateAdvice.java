package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.io.File;
import net.bytebuddy.asm.Advice;

/** Copied into the start of {@code File.createNewFile}, which fails with {@code IOException} when refused. */
public final class FileCreateAdvice {

    private FileCreateAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.This final File file) {
        return FileGate.create(file);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown,
            @Advice.Return final boolean created) {
        WrittenFiles.written(file, thrown == null && created);
    }
}
