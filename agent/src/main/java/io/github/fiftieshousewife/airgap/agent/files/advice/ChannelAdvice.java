package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.nio.file.Path;
import java.util.Set;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the start of the default file system's {@code newByteChannel}, {@code newFileChannel} and
 * {@code newAsynchronousFileChannel}, which every {@code Files} stream, writer and channel reaches. A file opened to
 * write, append or delete on close is checked as a write, and as a read too if opened to read; any other as a read.
 */
public final class ChannelAdvice {

    private ChannelAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.Argument(0) final Path path, @Advice.Argument(1) final Set<?> options) {
        return FileGate.channel(path, options);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}

