package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmMappings;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmMappingsTest;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Resource;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The tables an application's mapping files name come first, in the order mapped, typed by their mapping, the
// strongest evidence the loop has, with their keys and identities; a table no SQL was recorded for is found too, and
// a getter's weaker evidence doesn't change a mapped type.
class MappedInferenceTest {

    @Test
    void takesMappedTablesBeforeAndAboveTheRecordedSql() {
        final Recorded recorded = new Recorded();
        Arrays.asList("{\"line\":\"statement\",\"id\":\"s\",\"sql\":\"SELECT o.total AS t1 FROM orders o\","
                + "\"placeholders\":[],\"caller\":\"com.example.Dao.m(Dao.java:1)\"}",
                "{\"line\":\"column\",\"id\":\"s\",\"column\":\"t1\",\"read_as\":\"getString\"}")
                .forEach(line -> recorded.add((Map<?, ?>) JsonText.parse(line)));
        final String ddl = SchemaDdl.of(Inference.of(recorded, HbmMappings.of(Arrays.asList(
                new Resource("com/example/Order.hbm.xml", HbmMappingsTest.ORDER),
                new Resource("com/example/Customer.hbm.xml", HbmMappingsTest.CUSTOMER)))), "mysql");
        assertThat(ddl).contains("-- airgap: table orders, named by its mapping, com/example/Order.hbm.xml and 1 more\n"
                + "CREATE TABLE orders (\n    id bigint AUTO_INCREMENT, -- its mapping; key: its mapping's id\n"
                + "    placed_at timestamp, -- its mapping\n    total numeric(19,2), -- its mapping, getString\n",
                "CREATE TABLE customer (\n    id varchar(255), -- its mapping; key: its mapping's id\n");
    }
}
