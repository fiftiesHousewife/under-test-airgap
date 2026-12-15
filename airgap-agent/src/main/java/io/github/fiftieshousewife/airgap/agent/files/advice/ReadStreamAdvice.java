package io.github.fiftieshousewife.airgap.agent.files.advice;

import io.github.fiftieshousewife.airgap.agent.files.ReadGate;
import net.bytebuddy.asm.Advice;

/** Copied into the start of {@code FileInputStream}'s private {@code open}, which all its constructors reach. */
public final class ReadStreamAdvice {

    private ReadStreamAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final String name) {
        ReadGate.stream(name);
    }
}
