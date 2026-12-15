package io.github.fiftieshousewife.airgap.localstart.explore.lending.plans;

// The values of the plans' codes, as a repository finds a code's value by the code's name and the value's id: none
// asked for is the code's own name, and any id asked for finds none, as no code has values yet
final class PlanCodes {

    String find(final String code, final Object id) {
        return id == null ? code : null;
    }
}
