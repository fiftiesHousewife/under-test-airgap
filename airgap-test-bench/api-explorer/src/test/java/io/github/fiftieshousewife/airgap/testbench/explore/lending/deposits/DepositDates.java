package io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// The errors a chart meets, as a lending application words them: a date sent without the chart's own date format, a
// range that ends before it starts, and a first range that starts at neither 0 nor 1, whose arguments are the period's
// and the amount's starts as sent
final class DepositDates {

    private DepositDates() {
    }

    static Map<String, Object> formatNeeded() {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", "fromDate");
        error.put("developerMessage",
                "The parameter `fromDate` requires a `dateFormat` parameter to be passed with it.");
        return error;
    }

    static Map<String, Object> fromAfterTo() {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", "fromPeriod");
        error.put("developerMessage", "Failed data validation due to: fromperiod.greater.than.to.period.");
        return error;
    }

    static Map<String, Object> startIncorrect(final Object period, final Object amount) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", "Failed data validation due to: chart.slabs.range.start.incorrect.");
        error.put("args", Arrays.asList(Collections.emptyMap(),
                Collections.singletonMap("value", Arrays.asList(period, amount))));
        return error;
    }
}
