package io.github.fiftieshousewife.airgap.testbench.starting;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Keeps the application running once it is ready, for a person or a tool to send it requests: writes
 * {@code running.json}, saying where it serves, how to log in and where its SQL record is, and waits until that file
 * is deleted or the build is stopped. The application stops when it returns, as after any exercise. {@link #FILE}
 * is the file's name, in the loop's folder.
 */
public final class KeptRunning implements Exerciser {

    public static final String FILE = "running.json";
    private static final long CHECK_MILLIS = 500;

    private final File file;
    private final Map<String, Object> running;

    /**
     * @param folder the loop's folder, where the file is written
     * @param running what the file holds, as {@code schema/airgap-running.schema.json} says
     */
    public KeptRunning(final File folder, final Map<String, Object> running) {
        this.file = new File(folder, FILE);
        this.running = new LinkedHashMap<>(running);
    }

    @Override
    public void run() throws IOException, InterruptedException {
        final Map<String, Object> written = new LinkedHashMap<>();
        written.put("$schema", "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/"
                + "airgap-running.schema.json");
        written.putAll(running);
        Files.write(file.toPath(), JsonWriting.of(written).getBytes(StandardCharsets.UTF_8));
        try {
            while (file.isFile()) {
                Thread.sleep(CHECK_MILLIS);
            }
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
