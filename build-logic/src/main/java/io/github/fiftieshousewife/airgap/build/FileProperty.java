package io.github.fiftieshousewife.airgap.build;

import java.util.Collections;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.process.CommandLineArgumentProvider;

/**
 * A system property naming a file a task makes, such as a jar, for a test to read: the file is an input of the test,
 * and its path is read only as the test's JVM starts, once the file is made.
 */
public final class FileProperty implements CommandLineArgumentProvider {

    private final String name;
    private final Provider<RegularFile> file;

    /**
     * @param name the system property's name
     * @param file the file whose absolute path it holds
     */
    public FileProperty(final String name, final Provider<RegularFile> file) {
        this.name = name;
        this.file = file;
    }

    /** @return the system property's name */
    @Input
    public String getName() {
        return name;
    }

    /** @return the file whose absolute path it holds */
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public Provider<RegularFile> getFile() {
        return file;
    }

    @Override
    public Iterable<String> asArguments() {
        return Collections.singletonList("-D" + name + "=" + file.get().getAsFile().getAbsolutePath());
    }
}
