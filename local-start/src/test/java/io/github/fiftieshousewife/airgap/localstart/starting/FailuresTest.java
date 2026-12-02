package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A start that failed with nothing refused shows its exceptions, the root cause last, not its last lines of chatter;
// one with no exception shows its last lines; either names where its whole output is.
class FailuresTest {

    @Test
    void showsSpringBootsOwnDiagnosisWhenItGivesOne() {
        final List<String> output = Arrays.asList("ERROR o.s.b.SpringApplication : Application run failed",
                "***************************", "APPLICATION FAILED TO START", "***************************", "",
                "Description:", "", "Failed to bind properties under 'spring.datasource.hikari'", "",
                "    Reason: java.lang.RuntimeException: Failed to load driver class org.h2.Driver", "", "Action:");

        assertThat(Failures.shown(output, null)).containsExactly("Description:",
                "Failed to bind properties under 'spring.datasource.hikari'",
                "Reason: java.lang.RuntimeException: Failed to load driver class org.h2.Driver", "Action:");
    }

    @Test
    void showsTheExceptionsWithTheRootCauseLast() {
        final List<String> output = Arrays.asList("INFO starting", "org.springframework.beans.factory."
                + "BeanCreationException: Error creating bean 'dataSource'", "\tat org.example.Foo.bar(Foo.java:1)",
                "Caused by: java.lang.ClassNotFoundException: org.h2.Driver", "INFO cache created",
                "INFO cache created again");
        final List<String> shown = Failures.shown(output, new File("build", "start.log"));
        final List<String> quiet = Failures.shown(Arrays.asList("one", "two"), null);

        assertAll(
                () -> assertThat(shown).hasSize(3),
                () -> assertThat(shown.get(1)).isEqualTo("Caused by: java.lang.ClassNotFoundException: org.h2.Driver"),
                () -> assertThat(shown.get(2)).startsWith("(the whole output is in "),
                () -> assertThat(quiet).containsExactly("one", "two"));
    }
}
