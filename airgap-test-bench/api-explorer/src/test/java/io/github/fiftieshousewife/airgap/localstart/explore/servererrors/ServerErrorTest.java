package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.AbstractMap.SimpleImmutableEntry;
import org.junit.jupiter.api.Test;

// A server error is put down to the stand-in when a statement was refused or failed in the same request; to the
// application when it came only in a try varying one field, its value shown only if the explorer made it up; else to
// a missing row or a value the explorer couldn't find. Any other status is no server error.
class ServerErrorTest {

    @Test
    void saysWhyEachServerErrorHappened() {
        assertAll(
                () -> assertThat(ServerError.of(200, null, true)).isNull(),
                () -> assertThat(ServerError.of(404, null, false)).isNull(),
                () -> assertThat(ServerError.of(500, null, true)).startsWith("a statement the stand-in refused"),
                () -> assertThat(ServerError.of(500, new SimpleImmutableEntry<>("range", "1"), false))
                        .startsWith("only in the tries varying range=\"1\""),
                () -> assertThat(ServerError.of(503, new SimpleImmutableEntry<>("token", "t0k3n"), false))
                        .startsWith("only in the tries varying token:").doesNotContain("t0k3n"),
                () -> assertThat(ServerError.of(500, null, false)).startsWith("with every field at its best value"));
    }
}
