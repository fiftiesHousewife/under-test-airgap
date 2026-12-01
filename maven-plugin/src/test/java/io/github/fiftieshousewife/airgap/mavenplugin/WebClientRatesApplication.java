package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.IOException;
import org.springframework.http.client.reactive.JdkClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

// An application that reads a service's answer with Spring's WebClient and Jackson, through the JDK's HTTP client.
public final class WebClientRatesApplication {

    private WebClientRatesApplication() {
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final RatesApplication.Rates rates = WebClient.builder().clientConnector(new JdkClientHttpConnector()).build()
                .get().uri(LocalProfile.ratesUrl(arguments) + "/rates").retrieve()
                .bodyToMono(RatesApplication.Rates.class).block();
        Started.ifRates("WebClientRatesApplication", rates == null ? null : rates.base,
                rates == null ? null : rates.rates);
    }
}
