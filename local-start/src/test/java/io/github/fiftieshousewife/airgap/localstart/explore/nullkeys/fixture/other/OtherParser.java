package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.other;

import java.util.Map;

// Reads an allocation's rule by the same name, into another enum, through the enum's own valueOf
public final class OtherParser {

    private OtherParser() {
    }

    public static OtherType rule(final Map<String, String> item) {
        return OtherType.valueOf(item.get("paymentAllocationRule"));
    }
}
