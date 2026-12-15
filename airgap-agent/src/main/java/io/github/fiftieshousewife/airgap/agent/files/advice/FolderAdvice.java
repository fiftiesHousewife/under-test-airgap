package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.FileGate;
import io.github.fiftieshousewife.airgap.agent.files.WrittenFiles;
import java.io.File;
import net.bytebuddy.asm.Advice;

/**
 * Copied into {@code File.mkdir}, which {@code mkdirs} reaches for each folder. A refused folder isn't made and
 * answers {@code false}, as the JDK does for one it isn't allowed to make; a folder made is this JVM's own, so moving
 * it later is no read.
 */
public final class FolderAdvice {

    private FolderAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static boolean enter(@Advice.This final File folder) {
        return FileGate.change(folder);
    }

    @Advice.OnMethodExit
    @SuppressWarnings("PMD.AvoidReassigningParameters")
    static void exit(@Advice.This final File folder, @Advice.Enter final boolean refused,
            @Advice.Return(readOnly = false) boolean made) {
        made = made && !refused;
        WrittenFiles.made(folder, made);
    }
}
