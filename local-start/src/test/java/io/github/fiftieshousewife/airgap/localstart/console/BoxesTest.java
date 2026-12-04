package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// The loop's progress is drawn in plain ASCII, a box a start, closed when the next begins or the loop ends, every line
// the same width; a line too long for the box is wrapped at a space, and a word too long for it cut; a measure is a bar of fifteen marks filled in
// proportion, full when it may have no most.
class BoxesTest {

    @Test
    void drawsABoxAStartAndOneForHowTheLoopEnded() {
        final List<String> lines = new ArrayList<>();
        final Boxes boxes = new Boxes(lines::add);
        boxes.began(1);
        boxes.row("[x] db.example.invalid:1521 -> stood in: spring.datasource.url");
        boxes.began(2);
        boxes.row("[ok] ready, 0 new refused");
        boxes.bar("explore", 50, 200, "50 requests, 12 new statements");
        boxes.ended("finished", Arrays.asList("finished: ready, and stayed so, with nothing refused",
                "a line far too long to fit in one box, so it is wrapped at a space and carried on in the next line"));
        assertAll(
                () -> assertThat(lines).allMatch(line -> line.length() == Boxes.WIDTH),
                () -> assertThat(lines.get(0)).startsWith("+- start 1 ---").endsWith("-+"),
                () -> assertThat(lines.get(1)).startsWith("| [x] db.example.invalid:1521 -> stood in: spring"),
                () -> assertThat(lines.get(2)).matches("\\+-+\\+"),
                () -> assertThat(lines).contains(String.format("| %-72s |",
                        "explore  [####...........]  50 requests, 12 new statements")),
                () -> assertThat(lines.get(lines.size() - 5)).startsWith("+- finished --"),
                () -> assertThat(lines.get(lines.size() - 2)).startsWith("|   carried on in the next line"),
                () -> assertThat(lines.get(lines.size() - 1)).matches("\\+-+\\+"));
    }

    @Test
    void drawsAFullBarForAMeasureWithNoMost() {
        final List<String> lines = new ArrayList<>();
        new Boxes(lines::add).bar("explore", 3, 0, "3 requests");
        assertThat(lines.get(0)).contains("[###############]");
    }

    @Test
    void cutsAWordTooLongForTheBox() {
        final List<String> lines = new ArrayList<>();
        new Boxes(lines::add).row("Kept refused:\n  tcp " + String.join("", Collections.nCopies(90, "x")));
        assertAll(
                () -> assertThat(lines).hasSize(4),
                () -> assertThat(lines).allMatch(line -> line.length() == Boxes.WIDTH));
    }
}
