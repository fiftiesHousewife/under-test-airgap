package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ProductRepository;
import java.util.Collections;
import java.util.List;

@SuppressFBWarnings(
        value = {"UWF_UNWRITTEN_FIELD", "NP_UNWRITTEN_FIELD"},
        justification = "A fixture the walk reads, never runs")
public class Named {

    private ProductRepository products;

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (products.existsByName(body.get("name").getAsString())) {
            throw new IllegalArgumentException("name.taken");
        }
        final Object product = products.findByIdAndName(body.get("productId").getAsLong(),
                        body.get("name").getAsString())
                .orElseThrow(() -> new IllegalArgumentException("product.not.found"));
        return Collections.singletonList(product);
    }
}
