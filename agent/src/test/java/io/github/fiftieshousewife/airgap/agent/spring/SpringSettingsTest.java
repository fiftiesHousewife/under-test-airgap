package io.github.fiftieshousewife.airgap.agent.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Environment variables the shell sets about the running program aren't settings: _ holds the java binary's own path,
// which a JVM starting java, as Mockito's attach does, would otherwise seem to have read from it.
class SpringSettingsTest {

    @Test
    void leavesOutVariablesAboutTheProgramRunning() {
        assertAll(
                () -> assertThat(SpringSettings.isAboutTheProgram("_")).isTrue(),
                () -> assertThat(SpringSettings.isAboutTheProgram("JAVA_MAIN_CLASS_4242")).isTrue(),
                () -> assertThat(SpringSettings.isAboutTheProgram("DB_URL")).isFalse(),
                () -> assertThat(SpringSettings.isAboutTheProgram("spring.datasource.url")).isFalse());
    }
}
