package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.agentapi.ShippedSkills;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.api.Task;

// Before a guarded task runs, writes the AI assistant skills airgap ships into the build's root, where they are
// missing or out of date, with a console row for each (see ShippedSkills).
final class WriteSkills implements Action<Task> {

    private final File root;
    private final File compare;

    WriteSkills(final File root, final File compare) {
        this.root = root;
        this.compare = compare;
    }

    // The action for a task of the project: the skills go into the build's root, a newer one to compare into its build
    // folder's airgap/skills
    static WriteSkills of(final Project project) {
        final Project root = project.getRootProject();
        return new WriteSkills(root.getProjectDir(), new File(root.getLayout().getBuildDirectory().getAsFile().get(),
                "airgap/skills"));
    }

    @Override
    public void execute(final Task task) {
        try {
            ShippedSkills.written(root, compare).forEach(row -> task.getLogger().lifecycle("airgap: " + row));
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't write the skills airgap ships into " + root, e);
        }
    }
}
