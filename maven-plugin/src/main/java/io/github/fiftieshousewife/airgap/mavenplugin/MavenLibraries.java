package io.github.fiftieshousewife.airgap.mavenplugin;

import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.graph.Exclusion;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactResult;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResolutionException;

// Fetches what a stand-in database server runs on with Maven's own resolver, through the project's remote
// repositories and the local repository, as Maven fetches the project's dependencies: only when a system in the
// loop's settings needs one.
final class MavenLibraries implements ServerLibraries {

    private final RepositorySystem system;
    private final RepositorySystemSession session;
    private final List<RemoteRepository> repositories;

    MavenLibraries(final RepositorySystem system, final RepositorySystemSession session,
            final List<RemoteRepository> repositories) {
        this.system = system;
        this.session = session;
        this.repositories = new ArrayList<>(repositories);
    }

    @Override
    public List<File> fetch(final List<String> coordinates, final String leftOut) throws IOException {
        final CollectRequest request = new CollectRequest();
        request.setRepositories(repositories);
        for (final String each : coordinates) {
            request.addDependency(new Dependency(new DefaultArtifact(each), "runtime", false,
                    Collections.singletonList(new Exclusion(leftOut, "*", "*", "*"))));
        }
        try {
            final List<File> jars = new ArrayList<>();
            for (final ArtifactResult result : system.resolveDependencies(session, new DependencyRequest(request,
                    null)).getArtifactResults()) {
                jars.add(result.getArtifact().getFile());
            }
            return jars;
        } catch (DependencyResolutionException unfetched) {
            throw new IOException("can't fetch " + coordinates + " from the project's repositories: "
                    + unfetched.getMessage(), unfetched);
        }
    }
}
