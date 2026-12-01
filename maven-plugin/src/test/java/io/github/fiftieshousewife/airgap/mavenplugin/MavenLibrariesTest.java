package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResult;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResolutionException;
import org.eclipse.aether.resolution.DependencyResult;
import org.junit.jupiter.api.Test;

/**
 * A stand-in database server's jars come through Maven's own resolver and the project's repositories, each library
 * with what it depends on, but nothing from the group left out: Zonky's binaries for other machines. The resolver here
 * is a stand-in that notes what it was asked for and answers with one jar for each library.
 */
class MavenLibrariesTest {

    private static final RemoteRepository COMPANY = new RemoteRepository.Builder("company", "default",
            "https://repo.example.invalid/maven").build();

    private final List<DependencyRequest> asked = new ArrayList<>();

    private RepositorySystem resolver(final boolean fails) {
        return (RepositorySystem) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {RepositorySystem.class}, (proxy, method, arguments) -> {
                    final DependencyRequest request = (DependencyRequest) arguments[1];
                    asked.add(request);
                    if (fails) {
                        throw new DependencyResolutionException(new DependencyResult(request),
                                new IOException("not there"));
                    }
                    return resolved(request);
                });
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "Made-up names, compared as text; nothing opens them")
    private static DependencyResult resolved(final DependencyRequest request) {
        final List<ArtifactResult> results = new ArrayList<>();
        for (final Dependency dependency : request.getCollectRequest().getDependencies()) {
            results.add(new ArtifactResult(new ArtifactRequest()).setArtifact(dependency.getArtifact()
                    .setFile(new File(dependency.getArtifact().getArtifactId() + ".jar"))));
        }
        return new DependencyResult(request).setArtifactResults(results);
    }

    @Test
    void fetchesEachLibraryThroughTheProjectsRepositoriesLeavingOutTheGroup() throws IOException {
        final List<File> jars = new MavenLibraries(resolver(false), null, Collections.singletonList(COMPANY))
                .fetch(Arrays.asList("io.zonky.test:embedded-postgres:2.2.3", "org.slf4j:slf4j-simple:1.7.36"),
                        "io.zonky.test.postgres");
        final Dependency first = asked.get(0).getCollectRequest().getDependencies().get(0);
        assertAll(
                () -> assertThat(jars).extracting(File::getName)
                        .containsExactly("embedded-postgres.jar", "slf4j-simple.jar"),
                () -> assertThat(asked.get(0).getCollectRequest().getRepositories()).containsExactly(COMPANY),
                () -> assertThat(first.getScope()).isEqualTo("runtime"),
                () -> assertThat(first.getExclusions()).singleElement()
                        .satisfies(left -> assertThat(left.getGroupId()).isEqualTo("io.zonky.test.postgres")),
                () -> assertThat(first.getArtifact()).isEqualTo(new DefaultArtifact(
                        "io.zonky.test:embedded-postgres:2.2.3")));
    }

    @Test
    void saysWhatItCouldntFetch() {
        assertThatThrownBy(() -> new MavenLibraries(resolver(true), null, Collections.<RemoteRepository>emptyList())
                .fetch(Collections.singletonList("io.zonky.test:embedded-postgres:2.2.3"), "io.zonky.test.postgres"))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("io.zonky.test:embedded-postgres:2.2.3")
                .hasMessageContaining("project's repositories");
    }
}
