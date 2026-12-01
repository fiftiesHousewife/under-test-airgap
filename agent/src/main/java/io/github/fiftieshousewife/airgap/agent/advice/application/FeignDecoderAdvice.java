package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.spring.ParsedAnswers;
import net.bytebuddy.asm.Advice;

/** Copied into the start of each Feign decoder's {@code decode}, which reads every answer a Feign client gets. */
public final class FeignDecoderAdvice {

    private FeignDecoderAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object decoder, @Advice.Argument(0) final Object response,
            @Advice.Argument(1) final Object type) {
        ParsedAnswers.feign(decoder, response, type);
    }
}
