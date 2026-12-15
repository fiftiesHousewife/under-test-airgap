package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

// A run of a statement whose shape made a literal its first placeholder: the value bound to its one parameter goes to
// the second place in the shape, and the literal's value to the first, so a condition written in the statement reads as
// one bound to it
class RecordReaderTest {

    @Test
    void readsALiteralsValueAtItsPlaceInTheShapeBesideTheValuesBound() {
        final List<RecordReader.Recorded> read = new RecordReader().read(RecordLines.activeClientLookup("1000003"));

        assertThat(((Ran) read.get(0)).getBound()).containsExactly(new BoundValue(2, "1000003"),
                new BoundValue(1, "ACTIVE"));
    }
}
