package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.IOException;
import java.util.Collections;
import org.springframework.http.converter.json.GsonHttpMessageConverter;
import org.springframework.web.client.RestTemplate;

// An application that reads a service's answer with RestTemplate and Gson, as Spring code that chose Gson does.
public final class GsonRatesApplication {

    private GsonRatesApplication() {
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final GsonRates rates = new RestTemplate(Collections.singletonList(new GsonHttpMessageConverter()))
                .getForObject(LocalProfile.ratesUrl(arguments) + "/rates", GsonRates.class);
        Started.ifRates("GsonRatesApplication", rates == null ? null : rates.getBase(),
                rates == null ? null : rates.getRates());
    }
}
