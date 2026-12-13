package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

class NoneFoundTest {

    @Test
    void saysNoneWasFoundForAFieldASentenceNamesWithNotFoundOrDoesNotExist() {
        assertAll(
                () -> assertThat(NoneFound.isSaidOf("No user was found for this reset key", "key")).isTrue(),
                () -> assertThat(NoneFound.isSaidOf("Bad request. The code does not exist.", "code")).isTrue(),
                () -> assertThat(NoneFound.isSaidOf("No user was found for this reset key", "login")).isFalse(),
                () -> assertThat(NoneFound.isSaidOf("The key must be unique", "key")).isFalse());
    }

    @Test
    void saysNoneWasFoundForAMarkerASentenceQuotesWithNotFoundOrDoesNotExist() {
        assertAll(
                () -> assertThat(NoneFound.isSaidOfValue("Savings account with identifier agpsa6 does not exist",
                        "agpsa6")).isTrue(),
                () -> assertThat(NoneFound.isSaidOfValue("Account agpsa6 already exists", "agpsa6")).isFalse(),
                () -> assertThat(NoneFound.isSaidOfValue("Savings account with identifier agpsa6 does not exist",
                        "agqbt2")).isFalse(),
                () -> assertThat(NoneFound.isSaidOfValue("No account was found", "")).isFalse());
    }
}
