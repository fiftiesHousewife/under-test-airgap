package io.github.fiftieshousewife.airgap.localstart;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A fault in the loop itself, not in the application: its stack written to {@link #FILE}, failure.txt, in the
 * loop's folder beside the console's lines, since a build tool shows only its message, such as
 * {@code Index 0 out of bounds for length 0}, which says nothing of where. One whose message starts "airgap:" is
 * the loop saying what a person must do, and passes as it is.
 */
public final class LoopFailure {

    public static final String FILE = "failure.txt";
    private static final String OWN = "io.github.fiftieshousewife.airgap.";

    private LoopFailure() {
    }

    /** A run of the loop. */
    @FunctionalInterface
    public interface Loop {
        /**
         * @return how the loop ended
         * @throws IOException if the loop's files can't be read or written
         * @throws InterruptedException if the build is stopped
         */
        Outcome run() throws IOException, InterruptedException;
    }

    /**
     * @param folder the loop's folder
     * @param loop the loop's run, whose fault is kept
     * @return how the loop ended
     * @throws IOException if the loop's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // a fault anywhere in the loop is kept with its run
    public static Outcome kept(final File folder, final Loop loop) throws IOException, InterruptedException {
        try {
            return loop.run();
        } catch (RuntimeException fault) {
            if (String.valueOf(fault.getMessage()).startsWith("airgap:")) {
                throw new IllegalStateException(fault.getMessage(), fault);
            }
            Files.createDirectories(folder.toPath());
            final File file = new File(folder, FILE);
            Files.write(file.toPath(), stackOf(fault), StandardCharsets.UTF_8);
            throw new IllegalStateException("airgap: the local-start loop failed with " + fault + " at "
                    + whereIn(fault) + ", a fault in airgap, not in the application: please report it with its stack,"
                    + " in " + file, fault);
        }
    }

    // The first place in airgap's own code the fault passed, so a build's output shows where without the file
    static String whereIn(final Throwable fault) {
        final StackTraceElement[] stack = fault.getStackTrace();
        return Arrays.stream(stack).filter(at -> at.getClassName().startsWith(OWN)).findFirst()
                .map(String::valueOf).orElse(stack.length == 0 ? "an unknown place" : String.valueOf(stack[0]));
    }

    // Each line of the stack, and of each cause's after it
    static List<String> stackOf(final Throwable fault) {
        final List<String> lines = new ArrayList<>();
        for (Throwable each = fault; each != null; each = each.getCause()) {
            lines.add((each == fault ? "" : "Caused by: ") + each);
            Arrays.stream(each.getStackTrace()).forEach(at -> lines.add("\tat " + at));
        }
        return lines;
    }
}
