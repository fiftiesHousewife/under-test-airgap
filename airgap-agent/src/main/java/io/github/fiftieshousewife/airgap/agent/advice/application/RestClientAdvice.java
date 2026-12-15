package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.spring.ParsedAnswers;
import net.bytebuddy.asm.Advice;

/** Copied into the start of Spring's {@code RestClient} response spec's {@code body} and {@code toEntity}. */
public final class RestClientAdvice {

    private RestClientAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.This final Object spec, @Advice.Argument(0) final Object type) {
        ParsedAnswers.restClient(spec, type);
    }
}
