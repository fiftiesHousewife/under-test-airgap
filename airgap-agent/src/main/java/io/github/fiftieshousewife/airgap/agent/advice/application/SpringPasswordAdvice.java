package io.github.fiftieshousewife.airgap.agent.advice.application;

import net.bytebuddy.asm.Advice;

/**
 * Copied into Spring Security's {@code DaoAuthenticationProvider.additionalAuthenticationChecks}, the method that
 * compares the password given with the one the application keeps: it is always skipped, since it is copied in only
 * when the agent is told {@code passwords=any}.
 */
public final class SpringPasswordAdvice {

    private SpringPasswordAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static boolean enter() {
        return true;
    }
}
