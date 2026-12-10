package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A chop sends half the items left each try, keeps the half that changes the response and drops one that doesn't, and
// finds the item that changes it alone; an item whose field the response faults leaves the chop, and a chop no half
// changes ends with none found. Only a 400 with two items or more
// starts one.
class BinaryChopsTest {

    private static final String ROUTE = "POST /clients";
    private static final String FAULTED = "dateOfBirth";
    private static final String STUCK = "{\"errors\": [{\"field\": \"id\", \"at\": 1702}]}";

    private static List<List<String>> items(final String... fields) {
        return Arrays.stream(fields).map(Collections::singletonList).collect(Collectors.toList());
    }

    private static Map.Entry<Integer, String> response(final int status, final String body) {
        return new AbstractMap.SimpleImmutableEntry<>(status, body);
    }

    // The tries until the chop ends, the application responding otherwise only when the try adds the field needed, or
    // the field whose value it can't read, which it faults
    private static List<String> chopFor(final BinaryChops chops, final String needed, final List<String> found) {
        final List<String> tried = new ArrayList<>();
        while (chops.isOn(ROUTE)) {
            final Map.Entry<Integer, String> response = responseTo(chops, needed);
            tried.add(String.valueOf(response.getKey()));
            found.addAll(chops.after(ROUTE, response, FAULTED::equals));
        }
        return tried;
    }

    private static Map.Entry<Integer, String> responseTo(final BinaryChops chops, final String needed) {
        if (chops.adds(ROUTE, FAULTED)) {
            return response(400, "{\"field\": \"dateOfBirth\"}");
        }
        return chops.adds(ROUTE, needed) ? response(201, "{\"id\": 7}") : response(400, STUCK.replace("1702", "1703"));
    }

    @Test
    void findsTheItemThatChangesTheResponseInAboutAsManyTriesAsHalvingsPastAFaultedOne() {
        final BinaryChops chops = new BinaryChops();
        chops.start(ROUTE, items("active", FAULTED, "externalId", "firstname", "groupId", "mobileNo", "staffId",
                "savingsProductId"), response(400, STUCK));
        final List<String> found = new ArrayList<>();
        final List<String> tried = chopFor(chops, "firstname", found);
        assertAll(
                () -> assertThat(found).containsExactly("firstname"),
                () -> assertThat(tried).hasSizeLessThanOrEqualTo(5));
    }

    @Test
    void endsWithNoneFoundWhenNoHalfChangesTheResponseAndStartsOnlyAfterA400WithTwoItems() {
        final BinaryChops chops = new BinaryChops();
        chops.start(ROUTE, items("active", "externalId", "mobileNo"), response(400, STUCK));
        final List<String> found = new ArrayList<>();
        final List<String> tried = chopFor(chops, "lastname", found);
        chops.start(ROUTE, items("active", "externalId"), response(404, STUCK));
        final boolean afterA404 = chops.isOn(ROUTE);
        chops.start(ROUTE, items("active"), response(400, STUCK));
        assertAll(
                () -> assertThat(found).isEmpty(),
                () -> assertThat(tried).hasSize(2),
                () -> assertThat(afterA404).isFalse(),
                () -> assertThat(chops.isOn(ROUTE)).isFalse());
    }
}
