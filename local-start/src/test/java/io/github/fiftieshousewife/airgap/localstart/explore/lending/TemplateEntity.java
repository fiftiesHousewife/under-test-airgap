package io.github.fiftieshousewife.airgap.localstart.explore.lending;

// What a template is for, as reference data an application keeps in code: the code picks a constant by the number a
// request sends as its place among the constants
enum TemplateEntity {
    CLIENT("client"),
    LOAN("loan");

    private final String label;

    TemplateEntity(final String label) {
        this.label = label;
    }

    String getLabel() {
        return label;
    }
}
