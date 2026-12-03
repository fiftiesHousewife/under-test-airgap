package io.github.fiftieshousewife.airgap.localstart.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A call's target matches a system's address by host, and by port where both name one, whatever form each is in.
class AddressesTest {

    @Test
    void matchesByHostAndPortAcrossForms() {
        final String jdbc = "jdbc:postgresql://db.petclinic.example.com:5432/petclinic";

        assertAll(
                () -> assertThat(Addresses.match("db.petclinic.example.com", jdbc)).as("a lookup has no port").isTrue(),
                () -> assertThat(Addresses.match("db.petclinic.example.com:5432", jdbc)).isTrue(),
                () -> assertThat(Addresses.match("DB.petclinic.example.com:5432", jdbc)).isTrue(),
                () -> assertThat(Addresses.match("db.petclinic.example.com:6432", jdbc)).isFalse(),
                () -> assertThat(Addresses.match("other.example.com:5432", jdbc)).isFalse(),
                () -> assertThat(Addresses.match("api.example.com:443", "https://user@api.example.com/v1")).isTrue(),
                () -> assertThat(Addresses.match("ldap.example.com", "ldap://ldap.example.com:389/dc=x")).isTrue(),
                () -> assertThat(Addresses.match("", "")).isFalse());
    }
}
