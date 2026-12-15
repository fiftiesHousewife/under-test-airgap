package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

// A coverage chop run against an application the test scripts: the fields each 2xx covered and each try's status
final class Covering {

    static final String ROUTE = "POST /loans";
    static final List<String> FIELDS = Arrays.asList("allowPartialPeriod", "amortizationType",
            "buyDownFeeType", "capitalizedIncome", "externalId", "fixedLength", "fixedPrincipalPercentage", "noteText");
    static final Map.Entry<Integer, String> CREATED = response(200, "{\"resourceId\": 1}");
    private static final int MOST_TRIES = 30;

    final Set<String> covered = new TreeSet<>();
    final List<Integer> statuses = new ArrayList<>();

    static Map.Entry<Integer, String> response(final int status, final String body) {
        return new AbstractMap.SimpleImmutableEntry<>(status, body);
    }

    static List<List<String>> items() {
        return FIELDS.stream().map(Collections::singletonList).collect(Collectors.toList());
    }

    static Map.Entry<Integer, String> rejecting(final String field) {
        return response(400, String.format(Locale.ROOT, "{\"errors\": [{\"parameterName\": \"%s\"}]}", field));
    }

    // Sends each try's fields to the application until the chop ends; a response naming a field faults it
    BinaryChops covering(final Function<Set<String>, Map.Entry<Integer, String>> application) {
        final BinaryChops chops = new BinaryChops();
        chops.cover(ROUTE, items(), 200);
        while (chops.isOn(ROUTE) && statuses.size() < MOST_TRIES) {
            final Set<String> sent = FIELDS.stream().filter(field -> chops.adds(ROUTE, field))
                    .collect(Collectors.toCollection(TreeSet::new));
            final Map.Entry<Integer, String> response = application.apply(sent);
            statuses.add(response.getKey());
            if (response.getKey() == 200) {
                covered.addAll(sent);
            }
            chops.after(ROUTE, response, field -> response.getValue().contains("\"" + field + "\""));
        }
        return chops;
    }

    static List<String> allBut(final String... fields) {
        return FIELDS.stream().filter(field -> !Arrays.asList(fields).contains(field)).collect(Collectors.toList());
    }
}
