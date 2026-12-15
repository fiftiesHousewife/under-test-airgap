package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The main class is the word after the class path, unless an option comes there instead.
class PlacesMainClassTest {

    @Test
    void readsTheMainClassAfterTheClassPath() {
        assertAll(
                () -> assertThat(Places.mainClass(Arrays.asList("java", "-Xmx1g", "-cp", "a.jar:b", "org.example.App",
                        "--server.port=0"))).isEqualTo("org.example.App"),
                () -> assertThat(Places.mainClass(Arrays.asList("java", "-jar", "app.jar"))).isNull(),
                () -> assertThat(Places.mainClass(Arrays.asList("java", "-cp", "a.jar", "-jar"))).isNull());
    }
}
