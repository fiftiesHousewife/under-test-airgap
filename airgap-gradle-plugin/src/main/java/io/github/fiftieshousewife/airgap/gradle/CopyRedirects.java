package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.gradle.api.Action;
import org.gradle.api.Task;

// Before the component written for testing's tests run, puts its database redirects where the agent reads them: beside
// the task's report, as jdbc-redirects.txt, with each schema and stubs file a line names copied beside them, so the
// agent reads only files in its report's folder; stubs on the class path and a database's name are kept as they are.
// A component with no redirects leaves the folder as it is.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files the component the test bench wrote names, in"
        + " the project")
final class CopyRedirects implements Action<Task> {

    static final String FILE = "airgap-jdbc-redirects.txt";
    private static final String STUBS = "stubs=";

    private final File project;
    private final File resources;

    CopyRedirects(final File project, final File resources) {
        this.project = project;
        this.resources = resources;
    }

    @Override
    public void execute(final Task task) {
        final File redirects = new File(resources, FILE);
        if (!redirects.isFile()) {
            return;
        }
        final Path folder = Objects.requireNonNull(AnnounceReports.reportOf(task.getProject(), task.getName()).get()
                .getAsFile().toPath().getParent(), "the report's folder");
        try {
            Files.createDirectories(folder);
            final List<String> lines = new ArrayList<>();
            for (final String line : Files.readAllLines(redirects.toPath(), StandardCharsets.UTF_8)) {
                lines.add(withCopies(line, folder));
            }
            Files.write(folder.resolve("jdbc-redirects.txt"), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't put the component's redirects beside the report", e);
        }
    }

    // The line with each file it names after its dialect copied into the folder, and named there
    private String withCopies(final String line, final Path folder) throws IOException {
        final String[] parts = line.trim().split(" ");
        final StringBuilder copied = new StringBuilder();
        for (int at = 0; at < parts.length; at++) {
            copied.append(at == 0 ? "" : " ").append(at < 3 ? parts[at] : copy(parts[at], folder));
        }
        return copied.toString();
    }

    // A file the part names, copied, and named there; an option that names no file, such as database=<name> or
    // stubs=classpath:<resource>, as it is
    private static boolean namesAFile(final String part) {
        return part.startsWith(STUBS) ? !part.startsWith(STUBS + "classpath:") : !part.contains("=");
    }

    private String copy(final String part, final Path folder) throws IOException {
        if (!namesAFile(part)) {
            return part;
        }
        final boolean stubs = part.startsWith(STUBS);
        final File file = new File(project, stubs ? part.substring(STUBS.length()) : part);
        final Path copy = folder.resolve(file.getName());
        Files.copy(file.toPath(), copy, StandardCopyOption.REPLACE_EXISTING);
        return (stubs ? STUBS : "") + copy.toAbsolutePath();
    }
}
