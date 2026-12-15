package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

// A request's body bound to an object, its values read through getters
final class Order {

    private final String reference;
    private final int deliveryMethod;

    Order(final String reference, final int deliveryMethod) {
        this.reference = reference;
        this.deliveryMethod = deliveryMethod;
    }

    String getReference() {
        return reference;
    }

    int getDeliveryMethod() {
        return deliveryMethod;
    }
}
