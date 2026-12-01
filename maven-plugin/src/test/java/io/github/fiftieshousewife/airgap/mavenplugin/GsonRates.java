package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;

// Exchange rates as an application reads them with Gson: private fields with getters and no setters, which Gson
// sets and Jackson can't, so only an answer built for Gson starts the application.
@SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "Gson writes them")
public final class GsonRates {

    private String base;
    private Map<String, BigDecimal> rates;

    public String getBase() {
        return base;
    }

    public Map<String, BigDecimal> getRates() {
        return rates == null ? null : Collections.unmodifiableMap(rates);
    }
}
