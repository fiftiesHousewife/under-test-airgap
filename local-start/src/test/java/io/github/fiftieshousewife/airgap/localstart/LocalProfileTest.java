package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Profiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A Spring application given a stand-in as a setting must have the local profile active, or it would read none of
// the loop's settings and reach the real system; H2 in a database's dialect, redirected by the agent, needs none.
class LocalProfileTest {

    private static final List<Resource> SPRING = Collections.singletonList(
            new Resource("application.properties", "spring.jpa.open-in-view=false\n"));

    private static List<ExternalSystem> systems(final String approach) throws IOException {
        return LocalStartSettings.parse("{\"systems\": [{\"id\": \"petclinic-db\", \"addresses\":"
                + " [\"db.prd.example.invalid:5432\"], \"approach\": \"" + approach + "\"}]}", new File("."))
                .getSystems();
    }

    private static Profiles started(final String profiles) {
        return Profiles.of(Arrays.asList("java", "Main", "--spring.profiles.active=" + profiles),
                Collections.<String, String>emptyMap(), SPRING);
    }

    @Test
    void stopsASpringStartThatWouldntReadTheLoopsSettings() {
        assertAll(
                () -> assertThatThrownBy(() -> LocalProfile.checkActive(systems("local-postgres-server"),
                        started("postgres"), SPRING)).hasMessageContaining("petclinic-db")
                        .hasMessageContaining("--spring.profiles.active=<yours>,local"),
                () -> assertThatCode(() -> LocalProfile.checkActive(systems("local-postgres-server"),
                        started("postgres,local"), SPRING)).doesNotThrowAnyException(),
                () -> assertThatCode(() -> LocalProfile.checkActive(systems("h2-in-dialect"), started("postgres"),
                        SPRING)).doesNotThrowAnyException(),
                () -> assertThatCode(() -> LocalProfile.checkActive(systems("local-postgres-server"),
                        started("postgres"), Collections.<Resource>emptyList())).doesNotThrowAnyException());
    }
}
