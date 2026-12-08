package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.spring.AnyPassword;
import net.bytebuddy.asm.Advice;

/**
 * Copied into Spring Security's {@code DaoAuthenticationProvider.additionalAuthenticationChecks}, the method that
 * compares the password given with the one the application keeps: it is skipped when {@link AnyPassword} is on.
 */
public final class SpringPasswordAdvice {

    private SpringPasswordAdvice() {
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    static boolean enter() {
        return AnyPassword.isOn();
    }
}
