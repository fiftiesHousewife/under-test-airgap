package io.github.fiftieshousewife.airgap.localstart.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The tests' settings turn Hibernate's caches off, unless the project's own stand-in settings already give one of
// those settings a value; Spring's cache abstraction stays, as an application may need its cache manager to start
class CachesOffTest {

    private static final String QUERY_CACHE = "spring.jpa.properties.hibernate.cache.use_query_cache";

    @Test
    void addsEachCacheSettingTheSettingsDontAlreadyHold() {
        final Map<String, String[]> added = CachesOff.addedTo(Collections.singletonMap(QUERY_CACHE,
                new String[] {"true", "the project's"}));

        assertAll(
                () -> assertThat(added.get(QUERY_CACHE)).containsExactly("true", "the project's"),
                () -> assertThat(added.get("spring.jpa.properties.hibernate.cache.use_second_level_cache"))
                        .containsExactly("false", CachesOff.WHY),
                () -> assertThat(added).doesNotContainKey("spring.cache.type"));
    }
}
