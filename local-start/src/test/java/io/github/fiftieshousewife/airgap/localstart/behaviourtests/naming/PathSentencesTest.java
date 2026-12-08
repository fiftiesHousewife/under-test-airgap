package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A path ending in a word for making, changing or deleting names a form or an act on the thing before it; any other
// is its method and its words.
class PathSentencesTest {

    @Test
    void namesTheActAPathEndsIn() {
        assertAll(
                () -> assertThat(PathSentences.of("GET", "/owners/1/pets/new")).isEqualTo("showsTheFormForANewPet"),
                () -> assertThat(PathSentences.of("POST", "/owners/1/pets/new")).isEqualTo("addsAPet"),
                () -> assertThat(PathSentences.of("POST", "/owners/new")).isEqualTo("addsAnOwner"),
                () -> assertThat(PathSentences.of("GET", "/owners/1/edit")).isEqualTo("showsTheFormToEditTheOwner"),
                () -> assertThat(PathSentences.of("POST", "/categories/3/edit.do")).isEqualTo("updatesTheCategory"),
                () -> assertThat(PathSentences.of("GET", "/items/7/delete")).isEqualTo("deletesTheItem"),
                () -> assertThat(PathSentences.of("GET", "/owners?lastName=")).isEqualTo("getsOwners"),
                () -> assertThat(PathSentences.of("POST", "/login")).isEqualTo("postsToLogin"),
                () -> assertThat(PathSentences.of("GET", "/new")).isEqualTo("getsNew"),
                () -> assertThat(PathSentences.of("DELETE", "/orders/{orderId}")).isEqualTo("deletesOrdersByOrderId"));
    }
}
