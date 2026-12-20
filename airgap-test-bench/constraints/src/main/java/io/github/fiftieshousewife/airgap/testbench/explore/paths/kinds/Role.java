package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

// What an expression is, weakest first: a side of a condition takes the strongest role of its parts
enum Role {
    CONSTANT,
    STATE,
    REQUEST,
    PRESENCE,
    FIELD,
    COMPUTED,
    ROW,
    ROW_MEMBER,
    UNREAD;

    Role and(final Role other) {
        return compareTo(other) >= 0 ? this : other;
    }
}
