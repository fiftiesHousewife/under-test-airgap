package io.github.fiftieshousewife.airgap.localstart.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The tests' settings turn Spring's and Hibernate's caches off, unless the project's own stand-in settings already
// give one of those settings a value
class CachesOffTest {

    @Test
    void addsEachCacheSettingTheSettingsDontAlreadyHold() {
        final Map<String, String[]> added = CachesOff.addedTo(Collections.singletonMap("spring.cache.type",
                new String[] {"simple", "the project's"}));

        assertAll(
                () -> assertThat(added.get("spring.cache.type")).containsExactly("simple", "the project's"),
                () -> assertThat(added.get("spring.jpa.properties.hibernate.cache.use_second_level_cache"))
                        .containsExactly("false", CachesOff.WHY),
                () -> assertThat(added).containsKey("spring.jpa.properties.hibernate.cache.use_query_cache"));
    }
}
