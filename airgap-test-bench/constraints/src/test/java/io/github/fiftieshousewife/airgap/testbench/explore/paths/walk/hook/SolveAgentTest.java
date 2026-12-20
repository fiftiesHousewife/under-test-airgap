package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class SolveAgentTest {

    private static final String DESCRIPTOR = "(Ljava/lang/String;J)Ljava/lang/String;";

    @Test
    @DisplayName("A hooked handler runs as usual for a body without the solve marker")
    void runsAsUsualWithoutTheMarker() throws ReflectiveOperationException {
        assertThat(called("{}")).isEqualTo("ran {} 2");
    }

    @Test
    @DisplayName("A hooked handler that gives text gives the solve's answer for a body with the solve marker")
    void givesTheSolvesAnswerForTheMarker() throws ReflectiveOperationException {
        assertThat(called("{\"__airgapSolve\": {}}")).startsWith("{\"error\":");
    }

    private static String called(final String body) throws ReflectiveOperationException {
        final Class<?> hooked = new HookedLoader().loadClass(Hooked.class.getName());
        final Method create = hooked.getMethod("create", String.class, long.class);
        return (String) create.invoke(hooked.getConstructor().newInstance(), body, 2L);
    }

    private static final class HookedLoader extends ClassLoader {

        HookedLoader() {
            super(SolveAgentTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            if (!name.equals(Hooked.class.getName())) {
                return super.loadClass(name, resolve);
            }
            try (InputStream in = Hooked.class.getResourceAsStream("Hooked.class")) {
                final byte[] hooked = SolveAgent.hook(in.readAllBytes(), Collections.singletonList(
                        new String[] {Type.getInternalName(Hooked.class), "create", DESCRIPTOR}));
                return defineClass(name, hooked, 0, hooked.length);
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }
}
