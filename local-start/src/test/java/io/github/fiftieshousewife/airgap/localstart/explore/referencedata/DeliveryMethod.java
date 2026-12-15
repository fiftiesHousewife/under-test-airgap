package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

// Reference data kept in code: each constant a row with an id, a code and a label
enum DeliveryMethod {
    POST(1, "P", "Post"),
    COURIER(4, "C", "Courier"),
    COLLECTION(300, "S", "Collect from store");

    final String code;
    private final int id;
    private final String label;

    DeliveryMethod(final int id, final String code, final String label) {
        this.id = id;
        this.code = code;
        this.label = label;
    }

    int getId() {
        return id;
    }

    String getLabel() {
        return label;
    }
}
