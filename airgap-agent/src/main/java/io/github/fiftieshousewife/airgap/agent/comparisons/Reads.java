package io.github.fiftieshousewife.airgap.agent.comparisons;

// What the last two instructions of a method read, as its class is rewritten: the name of a field, or of a method
// called with no arguments that returns a value, such as a getter; null for anything else. A constant pushed leaves
// them as they were, so in strategyCode.equals("advanced") the value compared is still the field strategyCode
final class Reads {

    private String last;
    private String before;
    private boolean booleanLast;
    private boolean comparedLast;

    void read(final String name, final boolean isBoolean) {
        before = last;
        last = name;
        booleanLast = name != null && isBoolean;
        comparedLast = false;
    }

    // The last instruction was a comparing call, whose outcome its own probe keeps, so a jump on it needs none
    void compared() {
        comparedLast = true;
    }

    boolean lastIsCompared() {
        return comparedLast;
    }

    void other() {
        read(null, false);
    }

    // The name read by one of the last two instructions, the last first
    String name() {
        return last != null ? last : before;
    }

    boolean lastIsBoolean() {
        return booleanLast;
    }
}
