package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public final class Command {

    private final String text;
    private final String entityName;

    private Command(final String text, final String entity) {
        this.text = text;
        this.entityName = entity;
    }

    public static Command from(final String text, final String entity) {
        return new Command(text, entity);
    }

    public String json() {
        return text;
    }

    public String entity() {
        return entityName;
    }
}
