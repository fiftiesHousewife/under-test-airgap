package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.spring.ParsedAnswers;
import net.bytebuddy.asm.Advice;

/** Copied into the start of Spring's {@code RestTemplate.doExecute}, which every request it sends reaches. */
public final class RestTemplateAdvice {

    private RestTemplateAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.AllArguments final Object[] arguments) {
        ParsedAnswers.restTemplate(arguments);
    }
}
