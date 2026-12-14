package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The names a description gives as mandatory, up to a blank line or the optional ones
class MandatoryNamesTest {

    @Test
    void readsTheNamesAfterMandatoryFieldsUpToABlankLineOrTheOptionalOnes() {
        assertAll(
                () -> assertThat(MandatoryNames.in("AdHocQuery search.\n\nMandatory fields: entities\n\n"
                        + "Optional fields: loanStatus, offices")).containsExactly("entities"),
                () -> assertThat(MandatoryNames.in("Mandatory Fields: name, officeId Optional Fields: externalId"))
                        .containsExactly("name", "officeId"),
                () -> assertThat(MandatoryNames.in("Mandatory Fields\n\nsearch?query=000000001")).isEmpty(),
                () -> assertThat(MandatoryNames.in(null)).isEmpty());
    }
}
