package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.AbstractMap.SimpleImmutableEntry;
import org.junit.jupiter.api.Test;

// A server error is put down to the stand-in when a statement was refused or failed in the same request; to the
// application when only one field was changed from its best value, shown only if the explorer made it up; else to
// a missing row or a value the explorer couldn't find. Found by the Openfire trial, whose 500s were all the same on
// each database, and were its own: a rows-per-page of 0 it divides by, and users and groups that didn't exist.
class ServerErrorTest {

    @Test
    void saysWhyEachServerErrorHappened() {
        assertAll(
                () -> assertThat(ServerError.of(200, null, true)).isNull(),
                () -> assertThat(ServerError.of(404, null, false)).isNull(),
                () -> assertThat(ServerError.of(500, null, true)).startsWith("a statement the stand-in refused"),
                () -> assertThat(ServerError.of(500, new SimpleImmutableEntry<>("range", "0"), false))
                        .startsWith("only with range=\"0\" changed"),
                () -> assertThat(ServerError.of(503, new SimpleImmutableEntry<>("token", "t0k3n"), false))
                        .startsWith("only with token changed").doesNotContain("t0k3n"),
                () -> assertThat(ServerError.of(500, null, false)).startsWith("with every field at its best value"));
    }
}
