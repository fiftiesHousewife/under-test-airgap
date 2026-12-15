package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.URISyntaxException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

class EnumValueTest {

    private static Optional<String> valueOf(final String entity, final String field) throws URISyntaxException {
        final ClassNode type = TestClasses.fixture(entity);
        final FieldNode found = type.fields.stream().filter(each -> each.name.equals(field)).findFirst()
                .orElseThrow(IllegalStateException::new);
        return EnumValue.of(found, TestClasses.classes());
    }

    @Test
    void givesTheFirstConstantsNameForAnEnumKeptByNameAndItsPositionOtherwise() {
        assertAll(
                () -> assertThat(valueOf("Terms", "amortization")).contains("EQUAL_INSTALLMENTS"),
                () -> assertThat(valueOf("Owned", "currency")).contains("GBP"),
                () -> assertThat(valueOf("TermLoan", "kind")).contains("0"),
                () -> assertThat(valueOf("TermLoan", "repayment")).contains("0"));
    }

    // A number, text, an entity and a class not on the class path hold no enum
    @Test
    void givesNothingForAFieldThatHoldsNoEnum() {
        final FieldNode missing = new FieldNode(0, "gone", "Lno/such/Type;", null, null);
        final FieldNode primitive = new FieldNode(0, "count", "I", null, null);

        assertAll(
                () -> assertThat(valueOf("Terms", "frequency")).isEmpty(),
                () -> assertThat(valueOf("TermLoan", "note")).isEmpty(),
                () -> assertThat(valueOf("Member", "parent")).isEmpty(),
                () -> assertThat(EnumValue.of(missing, TestClasses.classes())).isEmpty(),
                () -> assertThat(EnumValue.of(primitive, TestClasses.classes())).isEmpty());
    }
}
