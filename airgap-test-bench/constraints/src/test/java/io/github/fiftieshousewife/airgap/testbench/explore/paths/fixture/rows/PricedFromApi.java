package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ProductRepository;
import java.util.Arrays;
import java.util.List;

@SuppressFBWarnings(
        value = {"UWF_UNWRITTEN_FIELD", "NP_UNWRITTEN_FIELD"},
        justification = "A fixture the walk reads, never runs")
public class PricedFromApi implements PricedApi {

    private ProductRepository products;

    @Override
    public List<Object> create(final Long productId, final String text) {
        return Arrays.asList(products.findById(productId).orElseThrow(IllegalStateException::new), text);
    }
}
