package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

// The format a field's text is written in, as a date's: a limit on the value, judged by the value source, not here
final class Format implements Kind {

    @Override
    public boolean isLimit() {
        return true;
    }
}
