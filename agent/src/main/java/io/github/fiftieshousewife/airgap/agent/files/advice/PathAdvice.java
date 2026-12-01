package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.nio.file.Path;
import net.bytebuddy.asm.Advice;

/**
 * Copied into the default file system's {@code createDirectory} and its delete (which {@code Files.delete} and
 * {@code deleteIfExists} reach): each changes the path it is given first. A folder made is this JVM's own.
 */
public final class PathAdvice {

    private PathAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final Path path) {
        FileGate.path(path);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit(@Advice.Argument(0) final Path path, @Advice.Origin("#m") final String method,
            @Advice.Thrown final Throwable thrown) {
        if ("createDirectory".equals(method)) {
            WrittenFiles.made(path, thrown == null);
        }
    }
}
