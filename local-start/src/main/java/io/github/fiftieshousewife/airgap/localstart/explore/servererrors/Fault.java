package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.With;

/**
 * The first exception a request met, as the agent kept it: the messages of it and its causes, its class, the frame it
 * was thrown at, a.b.C.method:12, and every frame, that one first.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Fault {

    String text;
    String exception;
    String at;
    @With List<String> frames;

    /**
     * @param text the messages of the exception and its causes
     * @param exception the exception's class
     * @param at the frame it was thrown at, its only frame until {@link #withFrames} gives the rest
     */
    public Fault(final String text, final String exception, final String at) {
        this(text, exception, at, Collections.singletonList(at));
    }
}
