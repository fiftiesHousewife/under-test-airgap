package io.github.fiftieshousewife.airgap.agent.routes;

// A JSON body read by its fields alone, as an immutable class Jackson builds through its constructor
final class OrderNote {

    private final String text;
    private final int priority;

    OrderNote(final String text, final int priority) {
        this.text = text;
        this.priority = priority;
    }

    String getText() {
        return text;
    }

    int getPriority() {
        return priority;
    }
}
