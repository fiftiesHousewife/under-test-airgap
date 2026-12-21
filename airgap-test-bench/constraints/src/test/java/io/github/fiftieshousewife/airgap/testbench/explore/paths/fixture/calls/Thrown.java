package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

public class Thrown {

    public int parsed(final String text) {
        try {
            if (text.isEmpty()) {
                throw new IllegalArgumentException("empty");
            }
            return Integer.parseInt(text);
        } catch (RuntimeException notANumber) {
            throw new IllegalStateException("not a number", notANumber);
        }
    }

    public void checked(final int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount");
        }
    }

    public void coded(final String name) {
        throw new IllegalArgumentException("error.msg." + name + ".invalid");
    }

    public void built(final String name) {
        throw new IllegalArgumentException(new StringBuilder().append("validation.").append(name).append(".blank")
                .toString());
    }
}
