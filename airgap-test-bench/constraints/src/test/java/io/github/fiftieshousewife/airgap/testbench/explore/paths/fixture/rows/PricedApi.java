package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import jakarta.ws.rs.PathParam;
import java.util.List;

public interface PricedApi {

    List<Object> create(@PathParam("productId") Long productId, String text);
}
