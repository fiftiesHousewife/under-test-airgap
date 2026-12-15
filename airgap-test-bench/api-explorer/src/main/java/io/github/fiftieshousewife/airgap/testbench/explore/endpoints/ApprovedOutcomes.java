package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Optional;

/**
 * The approved outcome of each POST endpoint, a file each in a folder, named as the endpoint's own folder is (see
 * {@link EndpointFolders}). An endpoint's outcome is compared with its approved one; an outcome is approved by
 * writing it there, once a person has read it.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "An endpoint's folder name, made plain")
public final class ApprovedOutcomes {

    private final File folder;

    /** @param folder the folder the approved outcomes are kept in */
    public ApprovedOutcomes(final File folder) {
        this.folder = folder;
    }

    /**
     * @param now how the endpoint ended in this run
     * @return how it compares with the approved outcome
     * @throws IOException if the approved outcome can't be read
     */
    public Verdict compare(final EndpointOutcome now) throws IOException {
        final File approved = file(now);
        return Verdict.of(approved.isFile() ? read(approved) : null, now);
    }

    private static EndpointOutcome read(final File approved) throws IOException {
        return EndpointOutcome.read(Values.object(JsonText.parse(new String(Files.readAllBytes(approved.toPath()),
                StandardCharsets.UTF_8)), approved.getName()));
    }

    /**
     * @param endpoint a POST endpoint, as {@code POST /clients}
     * @return whether its approved outcome holds a 2xx; false if it has none
     * @throws IOException if the approved outcome can't be read
     */
    public boolean hasSucceeded(final String endpoint) throws IOException {
        return approved(endpoint).map(EndpointOutcome::hasSucceeded).orElse(false);
    }

    /**
     * @param endpoint a POST endpoint, as {@code POST /clients}
     * @return its approved outcome, if it has one
     * @throws IOException if the approved outcome can't be read
     */
    public Optional<EndpointOutcome> approved(final String endpoint) throws IOException {
        final File approved = new File(folder, EndpointFolders.name(endpoint) + ".json");
        return approved.isFile() ? Optional.of(read(approved)) : Optional.empty();
    }

    /**
     * @param now how the endpoint ended in this run, to be approved
     * @throws IOException if it can't be written
     */
    public void approve(final EndpointOutcome now) throws IOException {
        Files.createDirectories(folder.toPath());
        Files.write(file(now).toPath(), JsonWriting.of(now.written()).getBytes(StandardCharsets.UTF_8));
    }

    private File file(final EndpointOutcome outcome) {
        return new File(folder, EndpointFolders.name(outcome.getEndpoint()) + ".json");
    }
}
