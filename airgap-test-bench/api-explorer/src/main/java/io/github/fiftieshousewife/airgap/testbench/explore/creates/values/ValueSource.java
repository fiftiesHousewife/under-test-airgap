package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

/** Where a value a create sends came from: the closed list each {@link SentValue} holds one of. */
public enum ValueSource {
    MARKER, EXAMPLE, COPIED, RUN_DATE, LATER_DATE, PLAIN, OFFERED, OTHER, FLIPPED, ROW, ROW_MADE_WITH_SQL, FRESH_ROW,
    PATH, ITEM, GIVEN, CHOSEN
}
