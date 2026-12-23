package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WithClassFilesTest {

    @Test
    @DisplayName("Takes a class its loader holds the class file of, and leaves one made while the JVM runs")
    void takesOnlyClassesWithAClassFile() {
        final Class<?> made = new ByteBuddy().subclass(Object.class)
                .name("io.github.fiftieshousewife.airgap.agent.start.MadeAtRunTime")
                .make()
                .load(WithClassFilesTest.class.getClassLoader(), ClassLoadingStrategy.Default.WRAPPER)
                .getLoaded();
        final WithClassFiles matcher = new WithClassFiles(any());
        assertThat(new boolean[] {
                matcher.matches(TypeDescription.ForLoadedType.of(WithClassFilesTest.class),
                        WithClassFilesTest.class.getClassLoader(), null, null, null),
                matcher.matches(TypeDescription.ForLoadedType.of(made), made.getClassLoader(), null, null, null)})
                .containsExactly(true, false);
    }
}
