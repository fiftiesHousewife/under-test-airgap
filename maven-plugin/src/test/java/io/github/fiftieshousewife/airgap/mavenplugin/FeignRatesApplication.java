package io.github.fiftieshousewife.airgap.mavenplugin;

import feign.Feign;
import feign.RequestLine;
import feign.gson.GsonDecoder;
import java.io.IOException;

// An application that reads a service's answer through a Feign client and its Gson decoder.
public final class FeignRatesApplication {

    private FeignRatesApplication() {
    }

    // The rates service, as a Feign client describes it.
    interface RatesService {
        @RequestLine("GET /rates")
        GsonRates rates();
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final GsonRates rates = Feign.builder().decoder(new GsonDecoder())
                .target(RatesService.class, LocalProfile.ratesUrl(arguments)).rates();
        Started.ifRates("FeignRatesApplication", rates == null ? null : rates.getBase(),
                rates == null ? null : rates.getRates());
    }
}
