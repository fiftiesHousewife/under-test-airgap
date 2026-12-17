package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.AbstractMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntityLookupsTest {

    @Test
    @DisplayName("A field passed as the id to a repository's lookup, or to a method passing it on, refers to its table")
    void readsTheTableEachFieldIsLookedUpIn() throws IOException {
        assertThat(new EntityLookups(FixtureMethods.classes())
                .of(FixtureMethods.FIXTURE + "lookups/LoanAssembler", FixtureMethods.method("lookups/LoanAssembler",
                        "assemble")))
                .containsOnly(entry("productId", "m_product.id"), entry("clientId", "m_client.client_id"));
    }

    private static Map.Entry<String, String> entry(final String path, final String table) {
        return new AbstractMap.SimpleImmutableEntry<>(path, table);
    }
}
