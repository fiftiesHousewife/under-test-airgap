package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class JpaEntitiesTest {

    private static String described(final MappedTable table) {
        return table.getName() + ": " + table.getColumns().stream().map(column -> column.getName() + " "
                + column.getJavaType() + (column.isKey() ? " key" : "") + (column.isIdentity() ? " identity" : ""))
                .collect(Collectors.joining(", "));
    }

    @Test
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own compiled classes")
    void readsEachEntitysTableAndColumnsFromItsCompiledClass() throws IOException, URISyntaxException {
        final File compiled = new File(JpaEntitiesTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        final List<String> tables = JpaEntities.in(Collections.singletonList(compiled)).stream()
                .map(JpaEntitiesTest::described).sorted().collect(Collectors.toList());
        assertThat(tables).containsExactly(
                "owner_entity: id java.lang.Long key identity, last_name java.lang.String",
                "pets: id java.lang.Long key identity, pet_name java.lang.String, birth_date java.time.LocalDate,"
                        + " weight java.math.BigDecimal, age java.lang.Integer, owner_ref java.lang.Long, vet_id"
                        + " java.lang.Long");
    }
}
