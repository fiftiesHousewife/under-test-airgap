package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ProductRepository;
import jakarta.ws.rs.PathParam;
import java.util.Arrays;
import java.util.List;

@SuppressFBWarnings(
        value = {"UWF_UNWRITTEN_FIELD", "NP_UNWRITTEN_FIELD"},
        justification = "A fixture the walk reads, never runs")
public class PricedByNumber {

    private ProductRepository products;

    public List<Object> create(@PathParam("productId") final long productId, final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Object product = products.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("product.not.found"));
        return Arrays.asList(product, body);
    }
}
