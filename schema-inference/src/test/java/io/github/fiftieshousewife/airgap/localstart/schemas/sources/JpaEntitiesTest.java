package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Amortization;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Currency;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.TermLoan;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.net.URISyntaxException;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class JpaEntitiesTest {

    @Test
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own compiled classes")
    void readsEachEntitysTableAndColumnsFromItsCompiledClass() throws IOException, URISyntaxException {
        final File compiled = new File(JpaEntitiesTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        final File fixtures = new File(TermLoan.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        final List<String> tables = JpaEntities.in(Arrays.asList(compiled, fixtures)).stream()
                .map(HbmMappingsTest::describe).filter(JpaEntitiesTest::isOwnFixture).sorted()
                .collect(Collectors.toList());
        assertThat(tables).containsExactly(
                "m_term_loan (its JPA entity, " + TermLoan.class.getName() + "): currency_code "
                        + Currency.class.getName() + ", loan_kind " + Amortization.class.getName() + ", repayment "
                        + Amortization.class.getName() + ", note java.lang.String",
                "owner_entity (its JPA entity, " + PetEntity.class.getName() + "$OwnerEntity): id java.lang.Long key"
                        + " identity, last_name java.lang.String",
                "pets (its JPA entity, " + PetEntity.class.getName() + "): id java.lang.Long key identity, pet_name"
                        + " java.lang.String, birth_date java.time.LocalDate, weight java.math.BigDecimal, age"
                        + " java.lang.Integer, owner_ref java.lang.Long, vet_id java.lang.Long");
    }

    // The entities this test is about, of the test classes' others
    private static boolean isOwnFixture(final String described) {
        return described.contains(TermLoan.class.getName()) || described.contains(PetEntity.class.getName());
    }
}
