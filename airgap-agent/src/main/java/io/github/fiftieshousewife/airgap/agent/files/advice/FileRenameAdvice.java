package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.CopyGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.io.File;
import net.bytebuddy.asm.Advice;

/**
 * Copied into {@code File.renameTo}, which changes both the file and where it goes, and reads the file, as a move
 * does. A refused rename is skipped and
 * answers {@code false}, as the JDK does for one it isn't allowed to make.
 */
public final class FileRenameAdvice {

    private FileRenameAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static boolean enter(@Advice.This final File file, @Advice.Argument(0) final File destination) {
        return CopyGate.rename(file, destination);
    }

    @Advice.OnMethodExit
    @SuppressWarnings("PMD.AvoidReassigningParameters")
    static void exit(@Advice.Enter final boolean refused, @Advice.Argument(0) final File destination,
            @Advice.Return(readOnly = false) boolean done) {
        done = done && !refused;
        WrittenFiles.made(destination, done);
    }
}
