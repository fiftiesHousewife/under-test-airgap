package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The application is named from its main class: its class's name without Application and the like, or its package's
// last part when what is left could be any application's
class ApplicationNameTest {

    @Test
    void namesTheApplicationFromItsMainClass() {
        assertAll(
                () -> assertThat(ApplicationName.of("org.springframework.samples.petclinic.PetClinicApplication"))
                        .isEqualTo("PetClinic"),
                () -> assertThat(ApplicationName.of("org.apache.fineract.ServerApplication")).isEqualTo("Fineract"),
                () -> assertThat(ApplicationName.of("com.example.ledger.Main")).isEqualTo("Ledger"),
                () -> assertThat(ApplicationName.of("Batch")).isEqualTo("Batch"),
                () -> assertThat(ApplicationName.of(null)).isEqualTo("the application"));
    }
}
