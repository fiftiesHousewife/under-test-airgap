package io.github.fiftieshousewife.airgap.localstart.explore.lending;

// A template's type, as reference data an application keeps in code rather than in a table: each constant holds the
// id a request sends, and the code finds the constant by comparing each one's id with it
enum TemplateType {
    DOCUMENT(0, "Document"),
    SMS(2, "SMS");

    private final int id;
    private final String label;

    TemplateType(final int id, final String label) {
        this.id = id;
        this.label = label;
    }

    int getId() {
        return id;
    }

    String getLabel() {
        return label;
    }
}
