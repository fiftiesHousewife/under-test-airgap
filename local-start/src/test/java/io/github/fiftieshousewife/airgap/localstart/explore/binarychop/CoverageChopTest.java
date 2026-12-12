package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import org.junit.jupiter.api.Test;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

// A coverage chop sends every optional field left at once. A 400 naming fields drops them; one naming none halves the
// group, so fields taken only apart each reach a 2xx and one rejected alone is dropped; any other status sends it again
// once, then halves it. It starts once a route, after a 2xx, and a binary chop on the same route goes first
class CoverageChopTest {

    private static final String ROUTE = Covering.ROUTE;
    private static final List<String> FIELDS = Covering.FIELDS;
    private static final Map.Entry<Integer, String> CREATED = Covering.CREATED;
    private final Covering run = new Covering();
    private final Set<String> covered = run.covered;
    private final List<Integer> statuses = run.statuses;

    private static Map.Entry<Integer, String> response(final int status, final String body) {
        return Covering.response(status, body);
    }

    private static List<List<String>> items() {
        return Covering.items();
    }

    private static Map.Entry<Integer, String> rejecting(final String field) {
        return Covering.rejecting(field);
    }

    private BinaryChops covering(final Function<Set<String>, Map.Entry<Integer, String>> application) {
        return run.covering(application);
    }

    private static List<String> allBut(final String... fields) {
        return Covering.allBut(fields);
    }

    @Test
    void fieldsThatGetAlongAreCoveredInOneTry() {
        covering(ignoredSent -> CREATED);
        assertAll(
                () -> assertThat(covered).containsExactlyElementsOf(FIELDS),
                () -> assertThat(statuses).containsExactly(200));
    }

    @Test
    void aFieldA400NamesIsSentAloneAndConfirmedRejectedBeforeTheRestAreCovered() {
        final BinaryChops chops = covering(sent -> sent.contains("buyDownFeeType") ? rejecting("buyDownFeeType")
                : CREATED);
        assertAll(
                () -> assertThat(covered).containsExactlyElementsOf(allBut("buyDownFeeType")),
                () -> assertThat(statuses).containsExactly(400, 400, 200, 200),
                () -> assertThat(chops.rejected(ROUTE)).containsExactly(Collections.singletonList("buyDownFeeType")),
                () -> assertThat(chops.apart(ROUTE)).isEmpty());
    }

    @Test
    void aFieldA400NamesThatAloneGetsA2xxIsTakenApartFromTheFieldFoundByHalvingTheOthers() {
        final BinaryChops chops = covering(sent -> sent.contains("fixedLength")
                && sent.contains("fixedPrincipalPercentage") ? rejecting("fixedLength") : CREATED);
        assertAll(
                () -> assertThat(covered).containsExactlyElementsOf(FIELDS),
                () -> assertThat(statuses.size()).isLessThanOrEqualTo(8),
                () -> assertThat(chops.rejected(ROUTE)).isEmpty(),
                () -> assertThat(chops.apart(ROUTE)).containsExactly(new AbstractMap.SimpleImmutableEntry<>(
                        Collections.singletonList("fixedLength"),
                        Collections.singletonList("fixedPrincipalPercentage"))));
    }

    @Test
    void twoFieldsTakenOnlyApartAreEachCoveredByHalvingAndNoneIsDropped() {
        final BinaryChops chops = covering(sent -> sent.contains("fixedLength")
                && sent.contains("fixedPrincipalPercentage") ? response(400, "{\"errors\": []}") : CREATED);
        assertAll(
                () -> assertThat(covered).containsExactlyElementsOf(FIELDS),
                () -> assertThat(statuses.size()).isLessThanOrEqualTo(5),
                () -> assertThat(chops.rejected(ROUTE)).isEmpty());
    }

    @Test
    void aFieldRejectedAloneWithoutBeingNamedIsDroppedOnceHalvedDownToIt() {
        final BinaryChops chops = covering(sent -> sent.contains("noteText") ? response(400, "{\"errors\": []}")
                : CREATED);
        assertAll(
                () -> assertThat(covered).containsExactlyElementsOf(allBut("noteText")),
                () -> assertThat(statuses.size()).isLessThanOrEqualTo(6),
                () -> assertThat(chops.rejected(ROUTE)).containsExactly(Collections.singletonList("noteText")));
    }

    @Test
    void aResponseOtherThanA2xxOrA400SendsTheGroupAgainOnceForEachStatusThenHalvesIt() {
        final List<Set<String>> groups = new ArrayList<>();
        final BinaryChops chops = covering(sent -> {
            groups.add(sent);
            return groups.size() > 1 && !sent.contains("noteText") ? CREATED
                    : response(groups.size() == 1 ? 404 : 403, "{}");
        });
        assertAll(
                () -> assertThat(groups.subList(0, 3)).containsOnly(new TreeSet<>(FIELDS)),
                () -> assertThat(covered).containsExactlyElementsOf(allBut("noteText")),
                () -> assertThat(chops.rejected(ROUTE)).containsExactly(Collections.singletonList("noteText")));
    }

    @Test
    void startsOnceARouteOnlyAfterA2xxAndABinaryChopOnTheRouteGoesFirst() {
        final BinaryChops chops = covering(ignoredSent -> CREATED);
        chops.cover(ROUTE, items(), 200);
        final boolean againAfterItEnded = chops.isOn(ROUTE);
        final BinaryChops afterA400 = new BinaryChops();
        afterA400.cover(ROUTE, items(), 400);
        final BinaryChops both = new BinaryChops();
        both.start(ROUTE, Arrays.asList(Collections.singletonList("active"), Collections.singletonList("staffId")),
                response(400, "{}"));
        both.cover(ROUTE, items(), 200);
        assertAll(
                () -> assertThat(againAfterItEnded).isFalse(),
                () -> assertThat(afterA400.isOn(ROUTE)).isFalse(),
                () -> assertThat(both.adds(ROUTE, "active")).isTrue(),
                () -> assertThat(both.adds(ROUTE, "externalId")).isFalse());
    }
}
