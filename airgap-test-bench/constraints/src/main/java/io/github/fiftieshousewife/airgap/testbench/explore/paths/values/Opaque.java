package io.github.fiftieshousewife.airgap.testbench.explore.paths.values;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/** An object a method run returned that can't be sent back, such as an enum's constant: not null, and its text. */
@Getter
@EqualsAndHashCode
public final class Opaque {

    private final String type;
    private final String text;

    /**
     * @param type its class's name
     * @param text what its {@code toString} gave
     */
    public Opaque(final String type, final String text) {
        this.type = type;
        this.text = text;
    }

    @Override
    public String toString() {
        return text;
    }
}
