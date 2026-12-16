package io.github.fiftieshousewife.airgap.testbench.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A stream's bytes, read whole over several chunks, or up to a limit")
class StreamBytesTest {

    private static final byte[] HELD = new byte[20_000];

    static {
        Arrays.fill(HELD, (byte) 7);
    }

    private static InputStream heldStream() {
        return new ByteArrayInputStream(HELD);
    }

    @Test
    void readsEveryByteOfAStreamLongerThanOneChunk() throws IOException {
        assertThat(StreamBytes.all(heldStream())).isEqualTo(HELD);
    }

    @Test
    void readsAShorterStreamWholeAndALongerOnePastTheLimit() throws IOException {
        final byte[] underLimit = StreamBytes.upTo(heldStream(), HELD.length);
        final byte[] overLimit = StreamBytes.upTo(heldStream(), 100);

        assertAll(
                () -> assertThat(underLimit).isEqualTo(HELD),
                () -> assertThat(overLimit.length).isGreaterThan(100).isLessThanOrEqualTo(HELD.length),
                () -> assertThat(StreamBytes.all(new ByteArrayInputStream(new byte[0]))).isEmpty());
    }
}
