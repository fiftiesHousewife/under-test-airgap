package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class Applying {

    private final Products products;

    public Applying(final Products products) {
        this.products = products;
    }

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final int amount = body.get("amount").getAsInt();
        final int term = body.get("term").getAsInt();
        orThrow(errors -> {
            if (term < 0) {
                throw new IllegalArgumentException("term.negative");
            }
            if (amount <= 0) {
                errors.add("amount.not.positive");
            }
        });
        final Product product = products.findById(body.get("productId").getAsLong())
                .orElseThrow(() -> new IllegalArgumentException("product.not.found"));
        if (amount > product.getMost()) {
            throw new IllegalStateException("amount.over.most");
        }
        checkTerm(Frequency.of(body.get("frequency").getAsInt()), term);
    }

    private static void checkTerm(final Frequency frequency, final int term) {
        if (frequency == Frequency.MONTHLY && term < 2) {
            throw new IllegalStateException("term.too.short");
        }
    }

    static void orThrow(final Consumer<List<String>> checks) {
        if (!errorsOf(checks).isEmpty()) {
            throw new IllegalArgumentException("validation.errors");
        }
    }

    private static List<String> errorsOf(final Consumer<List<String>> checks) {
        final List<String> errors = new ArrayList<>();
        checks.accept(errors);
        return errors;
    }

    public interface Products {

        Optional<Product> findById(long id);
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Product {

        private int most;

        public int getMost() {
            return most;
        }
    }

    public enum Frequency {
        DAILY,
        MONTHLY;

        static Frequency of(final int code) {
            return switch (code) {
                case 0 -> DAILY;
                case 1 -> MONTHLY;
                default -> throw new IllegalArgumentException("frequency.unknown");
            };
        }
    }
}
