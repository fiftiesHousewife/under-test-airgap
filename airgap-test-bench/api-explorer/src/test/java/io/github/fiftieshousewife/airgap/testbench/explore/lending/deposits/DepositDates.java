package io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits;

import java.util.LinkedHashMap;
import java.util.Map;

// The error a chart's date sent without the chart's own date format meets, as a lending application words it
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
}
