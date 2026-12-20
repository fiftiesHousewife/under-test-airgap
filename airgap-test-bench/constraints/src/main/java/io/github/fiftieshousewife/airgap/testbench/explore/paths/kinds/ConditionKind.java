package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

/**
 * What a condition on the way to an error site compares, classified once when it is read: a field present, a field's
 * kind of JSON value, a field against a constant, a field in a set, a field against another field, a row that exists,
 * a row's column in a state, a value only the application's code computes, the application's own state (a switch, the
 * user or the tenant), or a part the analysis couldn't read.
 */
public enum ConditionKind {
    PRESENCE,
    FIELD_TYPE,
    FIELD_CONSTANT,
    FIELD_IN_SET,
    FIELD_FIELD,
    ROW_EXISTS,
    ROW_STATE,
    COMPUTED,
    APPLICATION_STATE,
    UNREAD
}
