package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.SecureStreamGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.nio.file.Path;
import java.util.Set;
import net.bytebuddy.asm.Advice;

/** Copied into the start of a secure directory stream's {@code newByteChannel}. */
public final class SecureChannelAdvice {

    private SecureChannelAdvice() {
    }

    @Advice.OnMethodEnter
    static String enter(@Advice.This final Object stream, @Advice.Argument(0) final Path path,
            @Advice.Argument(1) final Set<?> options) {
        return SecureStreamGate.channelInFolder(stream, path, options);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Enter final String file, @Advice.Thrown final Throwable thrown) {
        WrittenFiles.written(file, thrown == null);
    }
}

