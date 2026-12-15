package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.List;
import java.util.Optional;

/**
 * Reads, from the application's class files, whether a NullPointerException's null value was an object an entity
 * embeds: followed down the frames as {@link NullKeys#along} follows it, to a getter of an entity whose field is
 * marked {@code @Embedded}. A row whose embedded columns are all NULL gives a null object, as a row made with SQL holds
 * NULL in each column that may be NULL.
 */
public final class NullEmbedded {

    private final ClassFiles classFiles;

    /** @param classFiles the application's class files */
    public NullEmbedded(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    /**
     * @param frames the frames of the exception, the one it was thrown at first, as the agent keeps them
     * @return the embedded object's table and columns, if the null value was one
     */
    public Optional<EmbeddedColumns> along(final List<ThrownAt> frames) {
        final FrameWalk walk = new FrameWalk(classFiles);
        walk.along(frames);
        final Embeddings embeddings = new Embeddings(classFiles);
        return walk.visited().stream().flatMap(frame -> frame.getValues().stream()
                .flatMap(value -> Makers.of(frame.getSources(), value).stream())).map(embeddings::returnedBy)
                .filter(Optional::isPresent).map(Optional::get).findFirst();
    }
}
