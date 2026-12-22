package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.has;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.refuse;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.text;

import java.util.Arrays;
import java.util.List;

public class Assigned {
    public void carried(final String json) {
        boolean seen = false;
        for (final String p : Arrays.asList(text(json).split(","))) {
            if ("b".equals(p)) {
                refuse(seen, "b.after.a");
            }
            if ("a".equals(p)) {
                seen = true;
            }
        }
    }

    public void twice(final String json) {
        final List<String> parts = Arrays.asList(text(json).split(","));
        final boolean a = has(parts, "a");
        final boolean b = has(parts, "b");
        refuse(a && b, "both");
        refuse(a, "a.only");
    }

    public void same(final String json) {
        final List<String> parts = Arrays.asList(text(json).split(","));
        int kind = 0;
        for (final String p : parts) {
            if ("a".equals(p)) {
                kind = 1;
            }
        }
        for (final String p : parts) {
            if ("b".equals(p)) {
                kind = 2;
            }
        }
        refuse(kind == 1, "a.not.b");
    }

    public void after(final String json) {
        final String text = text(json);
        int kind = 0;
        for (final String p : Arrays.asList(text.split(","))) {
            if ("a".equals(p)) {
                kind = 1;
            }
        }
        if (text.endsWith("b")) {
            kind = 2;
        }
        refuse(kind == 1, "a.not.b");
    }

    @SuppressWarnings("PMD.CognitiveComplexity")
    public void innerThenOuter(final String json) {
        int kind = 0;
        for (final String group : Arrays.asList(text(json).split(";"))) {
            for (final String code : Arrays.asList(group.split(","))) {
                if ("a".equals(code)) {
                    kind = 1;
                }
            }
            if (group.endsWith("b")) {
                kind = 2;
            }
        }
        refuse(kind == 1, "a.not.b");
    }

    public void readInSecond(final String json) {
        final List<String> parts = Arrays.asList(text(json).split(","));
        boolean seen = false;
        for (final String p : parts) {
            if ("a".equals(p)) {
                seen = true;
            }
        }
        for (final String p : parts) {
            if ("b".equals(p)) {
                seen = false;
            }
        }
        refuse(seen, "a.seen");
    }

    public void flagged(final String json) {
        final String text = text(json);
        int kind = 0;
        for (final String p : Arrays.asList(text.split(","))) {
            if (text.length() > 2) {
                kind = 2;
            }
            if ("a".equals(p)) {
                kind = 1;
            }
        }
        refuse(kind == 1, "a.last");
    }
}
