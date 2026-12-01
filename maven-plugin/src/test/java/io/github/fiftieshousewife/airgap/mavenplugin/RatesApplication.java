package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.web.client.RestTemplate;

// An application for the goal's test that reads a service's answer into its own class with RestTemplate and
// Jackson, as old Spring code does, and says it has started only if the answer has a base currency and rates.
public final class RatesApplication {

    private RatesApplication() {
    }

    // The exchange rates the service answers with, which Jackson sets.
    @SuppressFBWarnings(value = "UWF_UNWRITTEN_PUBLIC_OR_PROTECTED_FIELD", justification = "Jackson writes them")
    public static final class Rates {
        public String base;
        public Map<String, BigDecimal> rates;
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final Rates rates = new RestTemplate().getForObject(LocalProfile.ratesUrl(arguments) + "/rates", Rates.class);
        Started.ifRates("RatesApplication", rates == null ? null : rates.base, rates == null ? null : rates.rates);
    }
}
