package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.refuse;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.text;

import java.util.Arrays;

public class Exits {
    private static void notBad(final String code) {
        if ("bad".equals(code)) {
            throw new IllegalStateException("bad");
        }
    }

    public void caught(final String json) {
        for (final String code : Arrays.asList(text(json).split(","))) {
            try {
                notBad(code);
            } catch (IllegalStateException e) {
                continue;
            }
            refuse("7".equals(code), "code.seven");
        }
    }

    public void caughtLast(final String json) {
        int kind = 0;
        for (final String code : Arrays.asList(text(json).split(","))) {
            try {
                if ("bad".equals(code)) {
                    throw new IllegalStateException("bad");
                }
                kind = 1;
            } catch (IllegalStateException e) {
                kind = 2;
            }
        }
        refuse(kind == 2, "ended.bad");
    }

    @SuppressWarnings("PMD.CognitiveComplexity")
    public void labelled(final String json) {
        int kind = 0;
        outer:
        for (final String group : Arrays.asList(text(json).split(";"))) {
            for (final String code : Arrays.asList(group.split(","))) {
                if ("stop".equals(code)) {
                    break outer;
                }
                if ("a".equals(code)) {
                    kind = 1;
                }
            }
        }
        refuse(kind == 1, "a.before.stop");
    }

    public void broken(final String json) {
        int kind = 0;
        for (final String code : Arrays.asList(text(json).split(","))) {
            if ("stop".equals(code)) {
                break;
            }
            kind = "a".equals(code) ? 1 : 2;
        }
        refuse(kind == 1, "a.last");
    }
}
