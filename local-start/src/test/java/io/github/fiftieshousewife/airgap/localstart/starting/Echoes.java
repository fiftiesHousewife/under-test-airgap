package io.github.fiftieshousewife.airgap.localstart.starting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// A program for FileProgram's tests: writes each line it reads in capitals, or, given a third argument, waits first
// for that many seconds
public final class Echoes {

    private Echoes() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files the test names")
    public static void main(final String... arguments) throws IOException, InterruptedException {
        if (arguments.length > 2) {
            Thread.sleep(Long.parseLong(arguments[0]) * 1000);
        }
        final int in = arguments.length - 2;
        final List<String> lines = Files.readAllLines(Paths.get(arguments[in]), StandardCharsets.UTF_8).stream()
                .map(line -> line.toUpperCase(Locale.ROOT)).collect(Collectors.toList());
        Files.write(Paths.get(arguments[in + 1]), lines, StandardCharsets.UTF_8);
    }
}
