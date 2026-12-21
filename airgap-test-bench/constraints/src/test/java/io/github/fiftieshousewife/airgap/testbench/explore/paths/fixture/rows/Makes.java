package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Commands;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ProductRepository;
import java.util.Optional;

public class Makes {

    private final Opening opening;
    private final ClientRepository clients;
    private final Handling handling;

    public Makes(final Opening opening, final ClientRepository clients, final Handling handling) {
        this.opening = opening;
        this.clients = clients;
        this.handling = handling;
    }

    public Object createProductByCommand(final String text) {
        return handling.process(new Commands.Command("PRODUCT", "CREATE", 0));
    }

    public Object createProduct(final String text) {
        return opening.open(JsonParser.parseString(text).getAsJsonObject());
    }

    public Object createClient(final String text) {
        return clients.save(new LendRows.Client());
    }

    public Object renameClient(final String text) {
        final Optional<LendRows.Client> found = clients.findById(1L);
        return found.isPresent() ? clients.save(found.get()) : null;
    }

    public Object check(final String text) {
        return JsonParser.parseString(text).getAsJsonObject().has("id");
    }

    public interface Handling {

        Object process(Commands.Command command);
    }

    @Commands.HandlesCommand(entity = "PRODUCT", action = "CREATE")
    public static final class CreateProduct implements Handling {

        private final ProductRepository products;

        public CreateProduct(final ProductRepository products) {
            this.products = products;
        }

        @Override
        public Object process(final Commands.Command command) {
            return products.save(new LendRows.Product());
        }
    }

    @Commands.HandlesCommand(entity = "CLIENT", action = "CREATE")
    public static final class CreateClient implements Handling {

        private final ClientRepository clients;

        public CreateClient(final ClientRepository clients) {
            this.clients = clients;
        }

        @Override
        public Object process(final Commands.Command command) {
            return clients.save(new LendRows.Client());
        }
    }

    @Commands.HandlesCommand(entity = "PRODUCT", action = "DELETE")
    public static final class DeleteProduct implements Handling {

        @Override
        public Object process(final Commands.Command command) {
            return command;
        }
    }

    @Commands.HandlesCommand(entity = "CLIENT", action = "DELETE")
    public static final class DeleteClient implements Handling {

        @Override
        public Object process(final Commands.Command command) {
            return command;
        }
    }

    public interface Opening {

        Object open(JsonObject body);
    }

    public static final class ProductOpening implements Opening {

        private final ProductRepository products;

        public ProductOpening(final ProductRepository products) {
            this.products = products;
        }

        @Override
        public Object open(final JsonObject body) {
            return Optional.of(body).map(ignored -> products.saveAndFlush(new LendRows.Product())).orElse(null);
        }
    }
}
