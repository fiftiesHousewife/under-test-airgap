package example.airgap.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.SuppressForbidden;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

// An application that leaves a file where it runs, as a cache leaves its lock: "write" and a folder writes NAME in it,
// "read" and a folder prints what it holds, or the exception that stopped the read.
public final class LeftFile {

    public static final String NAME = "cache.lock";

    private LeftFile() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The path the test names, in its own folder")
    @SuppressForbidden("A program the test starts; the test reads the line it prints")
    public static void main(final String... arguments) throws IOException {
        final Path folder = Paths.get(arguments[1]);
        final Path file = folder.resolve(NAME);
        if ("write".equals(arguments[0])) {
            Files.createDirectories(folder);
            Files.write(file, "left by a start".getBytes(StandardCharsets.UTF_8));
            return;
        }
        try {
            System.out.println("read: " + new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        } catch (IOException refused) {
            System.out.println("not read: " + refused.getClass().getSimpleName());
        }
    }
}
