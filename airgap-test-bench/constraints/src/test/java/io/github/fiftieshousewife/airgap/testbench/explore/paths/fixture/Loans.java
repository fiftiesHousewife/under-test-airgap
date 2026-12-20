package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Optional;

public class Loans {

    private final ClientRepository clients;

    public Loans(final ClientRepository clients) {
        this.clients = clients;
    }

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Client client = clients.findById(body.get("clientId").getAsLong())
                .orElseThrow(() -> new IllegalArgumentException("client.not.found"));
        if (body.get("submittedOn").getAsInt() < client.getActivatedOn()) {
            throw new IllegalArgumentException("submitted.before.activation");
        }
    }

    public interface ClientRepository {

        Optional<Client> findById(long id);
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Client {

        private int activatedOn;

        public int getActivatedOn() {
            return activatedOn;
        }
    }
}
