package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.CopyGate;
import java.nio.file.Path;
import net.bytebuddy.asm.Advice;

/** Copied into the start of the default file system's {@code createSymbolicLink} and {@code createLink}. */
public final class LinkAdvice {

    private LinkAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final Path link, @Advice.Argument(1) final Path target,
            @Advice.Origin("#m") final String method) {
        CopyGate.link(link, target, "createSymbolicLink".equals(method));
    }
}
