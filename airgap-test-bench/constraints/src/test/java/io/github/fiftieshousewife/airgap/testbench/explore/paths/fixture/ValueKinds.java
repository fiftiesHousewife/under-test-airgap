package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import java.util.Locale;

public class ValueKinds {

    private int count;

    public Object parameter(final String text) {
        return text;
    }

    public Object text() {
        return "x";
    }

    public int number() {
        return 5;
    }

    public Object nothing() {
        return null;
    }

    public Object staticField() {
        return Locale.ROOT;
    }

    public int field(final ValueKinds other) {
        return other.count;
    }

    public int call(final String text) {
        return text.length();
    }

    public static int staticCall(final String text) {
        return Integer.parseInt(text);
    }

    public Object made() {
        return new StringBuilder();
    }

    public int sum(final int left, final int right) {
        return left + right;
    }

    public int stored(final int value) {
        final int doubled = value * 2;
        return doubled;
    }

    public int either(final boolean flag) {
        return flag ? 1 : 2;
    }

    public int length(final String[] parts) {
        return parts.length;
    }

    public String item(final String[] parts) {
        return parts[1];
    }

    public long widened(final int value) {
        return value;
    }

    public int counted(final int times) {
        int total = 0;
        for (int each = 0; each < times; each++) {
            total = total + each;
        }
        return total;
    }
}
