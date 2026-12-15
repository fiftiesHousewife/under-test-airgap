package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The stored procedures' stubs a person keeps for a system the loop stands in for with H2 in a database's dialect,
 * one JSON file a procedure in the adopted fixtures' {@code airgap/<system>/procedures/}, else in
 * {@code testing/airgap-procedures/<system>/} (schema/airgap-procedure-stub.schema.json),
 * checked and written as one text file the agent reads, {@code stubs-<system>.txt} in the loop's folder, since the
 * agent reads no JSON (see StubLines for its lines). Named on the system's redirect lines.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, and a system's id from the loop's"
        + " settings")
public final class ProcedureStubs {

    public static final String FOLDER = Fixtures.OLD_PROCEDURES;

    private ProcedureStubs() {
    }

    /**
     * @param fixtures where the system's stubs are kept
     * @param folder the loop's folder, where the text file is written
     * @param system the system whose stubs are read, from the folder named by its id
     * @return the text file written; null if the system has no stubs
     * @throws IOException if a stub can't be read, or isn't as its schema says, naming the file
     */
    public static File write(final Fixtures fixtures, final File folder, final ExternalSystem system)
            throws IOException {
        final List<String> lines = lines(fixtures, system);
        if (lines == null) {
            return null;
        }
        final File text = new File(folder, "stubs-" + system.getId() + ".txt");
        TextFiles.write(text, lines);
        return text;
    }

    /**
     * @param fixtures where the system's stubs are kept
     * @param system the system whose stubs are read
     * @return the lines the agent reads, for each stub in turn; null if the system has no stubs
     * @throws IOException if a stub can't be read, or isn't as its schema says, naming the file
     */
    public static List<String> lines(final Fixtures fixtures, final ExternalSystem system) throws IOException {
        final File[] stubs = fixtures.procedures(system.getId()).listFiles((ignored, name) -> name.endsWith(".json"));
        if (stubs == null || stubs.length == 0) {
            return null;
        }
        Arrays.sort(stubs);
        final List<String> lines = new ArrayList<>();
        for (final File stub : stubs) {
            lines.addAll(linesOf(stub));
        }
        return lines;
    }

    private static List<String> linesOf(final File stub) throws IOException {
        try {
            final Object read = JsonText.parse(new String(Files.readAllBytes(stub.toPath()), StandardCharsets.UTF_8));
            if (!(read instanceof Map)) {
                throw new IllegalArgumentException("it should be an object");
            }
            return StubLines.of((Map<?, ?>) read);
        } catch (IllegalArgumentException wrong) {
            throw new IOException("airgap: the procedure stub " + stub + " isn't as"
                    + " schema/airgap-procedure-stub.schema.json says: " + wrong.getMessage(), wrong);
        }
    }
}
