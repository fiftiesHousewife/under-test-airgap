package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.spring.ParsedAnswers;
import net.bytebuddy.asm.Advice;

/** Copied into the start of the methods of Spring's {@code WebClient} response spec that read an answer's body. */
public final class WebClientAdvice {

    private WebClientAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object spec, @Advice.Argument(0) final Object type,
            @Advice.Origin("#m") final String method) {
        ParsedAnswers.webClient(spec, type, method);
    }
}
