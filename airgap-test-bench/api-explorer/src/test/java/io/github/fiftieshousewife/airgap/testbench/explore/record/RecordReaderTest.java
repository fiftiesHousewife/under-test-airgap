package io.github.fiftieshousewife.airgap.testbench.explore.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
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

    @Test
    @DisplayName("A run and its result carry the code that ran the statement, as the ran line before them names it")
    void carriesTheCodeThatRanIt() {
        final String caller = "a.Service.find(Service.java:12)";
        final List<RecordReader.Recorded> read = new RecordReader().read(String.join("\n",
                RecordLines.ranBy("a.Other.load(Other.java:3)"), RecordLines.ranBy(caller),
                RecordLines.activeClientLookup("1")));
        assertAll(
                () -> assertThat(((Ran) read.get(0)).getCaller()).isEqualTo(caller),
                () -> assertThat(((Got) read.get(1)).getCaller()).isEqualTo(caller));
    }
}
