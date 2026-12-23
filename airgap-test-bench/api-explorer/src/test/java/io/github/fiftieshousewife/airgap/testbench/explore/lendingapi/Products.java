package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Product;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ProductRepository;

// POST /api/loanproducts: a loan product's short name is exactly four characters
public final class Products {

    private static final int SHORT_NAME = 4;
    private final ProductRepository products;

    public Products(final ProductRepository products) {
        this.products = products;
    }

    public String create(final String text) {
        final JsonObject body = sent(text);
        final String shortName = body.get("shortName").getAsString();
        if (shortName.length() != SHORT_NAME) {
            throw new IllegalArgumentException("product.short.name.length");
        }
        return Offices.created(products.save(new Product(null, body.get("name").getAsString(), shortName)).id());
    }

    private static JsonObject sent(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("name") || !body.has("shortName")) {
            throw new IllegalArgumentException("product.name.and.short.name.required");
        }
        return body;
    }
}
