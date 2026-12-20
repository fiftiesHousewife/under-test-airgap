package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

public class Dated {

    private final ClientRepository repository;

    public Dated(final ClientRepository repository) {
        this.repository = repository;
    }

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Client client = repository.findById(body.get("clientId").getAsLong())
                .orElseThrow(() -> new IllegalArgumentException("client.not.found"));
        final LocalDate submitted = LocalDate.parse(body.get("submittedOnDate").getAsString(),
                DateTimeFormatter.ofPattern(body.get("dateFormat").getAsString(), Locale.ENGLISH));
        if (submitted.isBefore(client.getActivationDate())) {
            throw new IllegalArgumentException("submitted.before.activation");
        }
    }

    public interface ClientRepository {

        Optional<Client> findById(long id);
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Client {

        private LocalDate activationDate;

        public LocalDate getActivationDate() {
            return activationDate;
        }
    }
}
