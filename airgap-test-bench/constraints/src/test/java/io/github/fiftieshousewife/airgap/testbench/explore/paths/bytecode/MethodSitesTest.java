package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Thrown;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class MethodSitesTest {

    private static List<Site> sites(final String name) throws IOException, AnalyzerException {
        return MethodSites.of(MethodConditions.of(Type.getInternalName(Thrown.class),
                Fixtures.method(Thrown.class, name)), MethodSitesTest::superclassOf);
    }

    private static List<String> sitesOf(final String name) throws IOException, AnalyzerException {
        return sites(name).stream().map(site -> site.getFailure().toString()).collect(Collectors.toList());
    }

    private static List<String> codesOf(final String name) throws IOException, AnalyzerException {
        return sites(name).stream().map(Site::code).collect(Collectors.toList());
    }

    private static String superclassOf(final String type) {
        try {
            final Class<?> superclass = Class.forName(type.replace('/', '.')).getSuperclass();
            return superclass == null ? null : Type.getInternalName(superclass);
        } catch (ClassNotFoundException unknown) {
            return null;
        }
    }

    @Test
    @DisplayName("A throw no handler in its method catches is a site")
    void readsAThrowAsASite() throws IOException, AnalyzerException {
        assertThat(sitesOf("checked")).containsExactly("new IllegalArgumentException");
    }

    @Test
    @DisplayName("A throw its own method catches is no site; the handler's throw is")
    void readsTheHandlersThrowNotTheCaughtOne() throws IOException, AnalyzerException {
        assertThat(sitesOf("parsed")).containsExactly("new IllegalStateException");
    }

    @Test
    @DisplayName("A site's code is the text its exception is made with, each part only the request decides a star")
    void readsAConcatenatedCode() throws IOException, AnalyzerException {
        assertThat(codesOf("coded")).containsExactly("error.msg.*.invalid");
    }

    @Test
    @DisplayName("A code built by appending to a StringBuilder is read part by part")
    void readsAnAppendedCode() throws IOException, AnalyzerException {
        assertThat(codesOf("built")).containsExactly("validation.*.blank");
    }
}
