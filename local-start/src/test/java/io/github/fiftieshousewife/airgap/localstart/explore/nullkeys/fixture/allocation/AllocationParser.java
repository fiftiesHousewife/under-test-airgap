package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.allocation;

import java.util.Map;

// Reads an allocation's rule by its name and turns it into an AllocationType, as a parser passing a constant enum
// class and the text to a lookup does
public final class AllocationParser {

    private AllocationParser() {
    }

    public static AllocationType rule(final Map<String, Object> item) {
        return Enum.valueOf(AllocationType.class, text(item.get("paymentAllocationRule")));
    }

    private static String text(final Object value) {
        return value == null ? null : value.toString();
    }
}
