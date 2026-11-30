package io.github.fiftieshousewife.airgap.agent.advice.application;

import io.github.fiftieshousewife.airgap.agent.cucumber.CucumberScenarios;
import net.bytebuddy.asm.Advice;

/**
 * Copied into Cucumber's {@code Runner.runPickle}, which runs one scenario: its object factory's start (where
 * cucumber-spring starts Spring), its hooks and its steps. The scenario is the running test until it ends.
 */
public final class CucumberScenarioAdvice {

    private CucumberScenarioAdvice() {
    }

    @Advice.OnMethodEnter
    static void enter(@Advice.Argument(0) final Object scenario) {
        CucumberScenarios.enter(scenario);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void exit() {
        CucumberScenarios.leave();
    }
}
