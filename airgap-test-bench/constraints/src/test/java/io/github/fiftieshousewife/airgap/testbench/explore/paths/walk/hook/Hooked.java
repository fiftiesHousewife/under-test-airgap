package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

public class Hooked {

    public String create(final String text, final long count) {
        return "ran " + text + " " + count;
    }
}
