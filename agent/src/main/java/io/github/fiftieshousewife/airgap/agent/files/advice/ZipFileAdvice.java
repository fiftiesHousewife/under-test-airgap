package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.ReadGate;
import java.io.File;
import net.bytebuddy.asm.Advice;

/** Copied into the start of JDK 8's {@code ZipFile} constructor that every other reaches, which reads the file. */
public final class ZipFileAdvice {

    private ZipFileAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final File file) {
        ReadGate.stream(file == null ? null : file.getPath());
    }
}
