package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.refuse;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.text;

import java.util.Arrays;

public class Passes {

    private static final String FLAGS = "true,false";
    private final boolean strict = Boolean.parseBoolean("true");

    private static void nonEmpty(final String group) {
        if (group.isEmpty()) {
            throw new IllegalArgumentException("group.empty");
        }
    }

    private static void notMain(final String code) {
        if ("main".equals(code)) {
            throw new IllegalArgumentException("code.main");
        }
    }

    public void message(final String json) {
        final String value = text(json);
        boolean invalid = true;
        for (final String allowed : Arrays.asList(FLAGS.split(","))) {
            if (allowed.equals(value)) {
                invalid = false;
                break;
            }
        }
        String problem = null;
        if (invalid) {
            problem = "flag.not.boolean";
        }
        refuse(problem != null, "flag.not.boolean");
    }

    public void last(final String json) {
        int kind = 0;
        for (final String part : Arrays.asList((text(json) + ",b").split(","))) {
            if ("a".equals(part)) {
                kind = 1;
            }
            if ("b".equals(part)) {
                kind = 2;
            }
        }
        refuse(kind == 1, "ended.on.a");
    }

    public void checked(final String json) {
        for (final String code : Arrays.asList(text(json).split(","))) {
            notMain(code);
            if (code.isEmpty()) {
                throw new IllegalArgumentException("code.empty");
            }
        }
    }

    public void grouped(final String json) {
        boolean found = false;
        for (final String group : Arrays.asList(text(json).split(";"))) {
            nonEmpty(group);
            for (final String code : Arrays.asList(group.split(","))) {
                if ("main".equals(code)) {
                    found = true;
                }
            }
        }
        refuse(found, "code.found");
    }

    @SuppressWarnings("PMD.PreserveStackTrace")
    public void numbered(final String json) {
        boolean seven = false;
        for (final String code : Arrays.asList(text(json).split(","))) {
            try {
                Integer.parseInt(code);
            } catch (NumberFormatException notANumber) {
                throw new IllegalArgumentException("code.not.number");
            }
            if ("7".equals(code)) {
                seven = true;
            }
        }
        refuse(seven, "code.seven");
    }

    public void sequential(final String json) {
        int kind = 1;
        if ("a".equals(text(json))) {
            kind = 2;
        }
        if (strict) {
            kind = 3;
        }
        refuse(kind == 2, "was.a");
    }
}
