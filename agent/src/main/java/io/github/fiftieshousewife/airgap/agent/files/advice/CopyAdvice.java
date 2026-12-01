package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.CopyGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.nio.file.Path;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the default file system's {@code copy} and {@code move}, which read the file and write where it goes;
 * a move changes where it was too.
 */
public final class CopyAdvice {

    private CopyAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.Argument(0) final Path source, @Advice.Argument(1) final Path target,
            @Advice.Origin("#m") final String method) {
        return "move".equals(method) ? CopyGate.move(source, target) : CopyGate.copy(source, target);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}
