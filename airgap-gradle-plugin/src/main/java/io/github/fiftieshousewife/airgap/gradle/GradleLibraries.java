package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.ModuleDependency;
import org.gradle.api.artifacts.ResolveException;

// Fetches what a stand-in database server runs on through the project's own repositories, in a configuration of its
// own, so nothing is added to the project's: only when a system in the loop's settings needs one.
final class GradleLibraries implements ServerLibraries {

    private final Project project;

    GradleLibraries(final Project project) {
        this.project = project;
    }

    @Override
    public List<File> fetch(final List<String> coordinates, final String leftOut) throws IOException {
        final Dependency[] dependencies = new Dependency[coordinates.size()];
        for (int each = 0; each < dependencies.length; each++) {
            final ModuleDependency dependency = (ModuleDependency) project.getDependencies()
                    .create(coordinates.get(each));
            dependency.exclude(Collections.singletonMap("group", leftOut));
            dependencies[each] = dependency;
        }
        try {
            return new ArrayList<>(project.getConfigurations().detachedConfiguration(dependencies).resolve());
        } catch (ResolveException unfetched) {
            throw new IOException("can't fetch " + coordinates + " from the project's repositories: "
                    + unfetched.getMessage(), unfetched);
        }
    }
}
