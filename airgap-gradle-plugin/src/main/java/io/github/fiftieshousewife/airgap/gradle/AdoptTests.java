package io.github.fiftieshousewife.airgap.gradle;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.gradle.api.Action;
import org.gradle.api.Task;

// Adopts the component written for testing: copies each file the test bench generated into src/characterization-tests,
// to commit, never over a file already there, with the paths its settings name moved to the adopted folder. From then
// on the test bench no longer generates it, and characterizationTests compiles the adopted copy.
final class AdoptTests implements Action<Task> {

    private final File generated;
    private final File adopted;

    AdoptTests(final File generated, final File adopted) {
        this.generated = generated;
        this.adopted = adopted;
    }

    @Override
    public void execute(final Task task) {
        if (!generated.isDirectory()) {
            throw new IllegalStateException("airgap: nothing to adopt in " + generated
                    + ": run airgapTestBench first");
        }
        adoptAll();
        task.getLogger().lifecycle("airgap: adopted the component written for testing into {}: commit it", adopted);
    }

    private void adoptAll() {
        try (Stream<Path> files = Files.walk(generated.toPath())) {
            for (final Path file : files.filter(Files::isRegularFile).collect(Collectors.toList())) {
                adopt(file, adopted.toPath().resolve(generated.toPath().relativize(file)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't adopt the component written for testing", e);
        }
    }

    private void adopt(final Path file, final Path copy) throws IOException {
        if (Files.exists(copy)) {
            return;
        }
        Files.createDirectories(Objects.requireNonNull(copy.getParent(), "the adopted file's folder"));
        final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        Files.write(copy, text.replace(CharacterizationTests.GENERATED + "/", CharacterizationTests.ADOPTED + "/")
                .getBytes(StandardCharsets.UTF_8));
    }
}
