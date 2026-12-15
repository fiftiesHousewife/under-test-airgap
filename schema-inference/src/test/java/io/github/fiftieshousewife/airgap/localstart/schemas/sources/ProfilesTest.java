package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A profile's settings file counts only when its profile is active, from an argument, else the environment, else the
// application's own settings, as Spring has it; so Petclinic's MySQL profile, which runs its SQL at start, doesn't
// speak for a start on Postgres.
class ProfilesTest {

    private static final List<Resource> FILES = Arrays.asList(
            new Resource("application.properties", "spring.profiles.active=cloud\n"),
            new Resource("application-mysql.properties", "spring.sql.init.mode=always"),
            new Resource("application-postgres.properties", "spring.sql.init.mode=never"));

    @Test
    void countsOnlyTheActiveProfilesFiles() {
        final Profiles postgres = Profiles.of(Arrays.asList("java", "-cp", "app.jar", "Main",
                "--spring.profiles.active=postgres,local"), Collections.singletonMap("SPRING_PROFILES_ACTIVE", "audit"),
                FILES);
        final Profiles inSettings = Profiles.of(Collections.<String>emptyList(),
                Collections.<String, String>emptyMap(), FILES);
        assertAll(
                () -> assertThat(postgres.counts("application-postgres.properties")).isTrue(),
                () -> assertThat(postgres.counts("BOOT-INF/classes/application-audit.yml")).isFalse(),
                () -> assertThat(postgres.isActive("local")).isTrue(),
                () -> assertThat(postgres.counts("application-mysql.properties")).isFalse(),
                () -> assertThat(postgres.counts("application.properties")).isTrue(),
                () -> assertThat(inSettings.counts("application-cloud.yaml")).isTrue(),
                () -> assertThat(SchemaSources.of(FILES, postgres)).isEmpty());
    }
}
