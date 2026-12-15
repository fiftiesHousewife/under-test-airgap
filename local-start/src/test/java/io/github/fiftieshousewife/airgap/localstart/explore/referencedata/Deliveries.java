package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import java.util.Arrays;

// Lookups of a delivery method: by its id through a getter, by its code read directly, and a filter on something
// other than a parameter
final class Deliveries {

    private final int fallback;

    Deliveries(final int fallback) {
        this.fallback = fallback;
    }

    DeliveryMethod byId(final String order, final int id) {
        return Arrays.stream(DeliveryMethod.values()).filter(each -> each.getId() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(order));
    }

    static DeliveryMethod byCode(final String code) {
        return Arrays.stream(DeliveryMethod.values()).filter(each -> each.code.equals(code)).findFirst()
                .orElseThrow(IllegalArgumentException::new);
    }

    DeliveryMethod byFallback() {
        return Arrays.stream(DeliveryMethod.values()).filter(each -> each.getId() == fallback).findFirst()
                .orElseThrow(IllegalArgumentException::new);
    }
}
