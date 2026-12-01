package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.IOException;
import org.springframework.web.client.RestClient;

// An application that reads a service's answer with Spring's RestClient and Jackson, as newer Spring code does.
public final class RestClientRatesApplication {

    private RestClientRatesApplication() {
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final RatesApplication.Rates rates = RestClient.create().get().uri(LocalProfile.ratesUrl(arguments) + "/rates")
                .retrieve().body(RatesApplication.Rates.class);
        Started.ifRates("RestClientRatesApplication", rates == null ? null : rates.base,
                rates == null ? null : rates.rates);
    }
}
