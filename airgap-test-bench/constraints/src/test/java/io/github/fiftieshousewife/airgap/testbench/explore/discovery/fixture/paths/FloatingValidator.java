package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.paths;

import java.util.Map;

public final class FloatingValidator {

    public static final class Product {

        private final boolean floating;

        public Product(final boolean floating) {
            this.floating = floating;
        }


        public boolean isFloating() {
            return floating;
        }

        public boolean isRecalculated() {
            return !floating;
        }
    }

    public interface Products {
        Product find(Long id);
    }

    private final Products products;

    public FloatingValidator(final Products products) {
        this.products = products;
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // a test of a row read, above a test of a flag, is the shape read
    public void validate(final Map<String, Object> body) {
        final Product product = products.find((Long) body.get("productId"));
        if (body.get("isEqual") != null) {
            if ((Boolean) body.get("isEqual") && product.isRecalculated()) {
                throw new IllegalStateException("recalculated");
            }
        }
        if (product.isFloating()) {
            rejectRate(body);
        }
    }

    private static void rejectRate(final Map<String, Object> body) {
        if (body.get("rate") != null) {
            throw new IllegalArgumentException("rate");
        }
    }

    public void exclusive(final Map<String, Object> body, final String json) {
        if (!json.isEmpty()) {
            if (body.get("a") != null && body.get("b") != null) {
                throw new IllegalArgumentException("b");
            }
        }
    }
}
