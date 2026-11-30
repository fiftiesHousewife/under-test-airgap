package io.cucumber.plugin.event;

/** A stand-in for Cucumber's place in a feature file. */
public final class Location {

    private final int line;

    /** @param line the line */
    public Location(final int line) {
        this.line = line;
    }

    /** @return the line */
    public int getLine() {
        return line;
    }
}
