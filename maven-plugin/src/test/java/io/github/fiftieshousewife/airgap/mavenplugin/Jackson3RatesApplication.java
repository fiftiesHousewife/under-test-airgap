package io.github.fiftieshousewife.airgap.mavenplugin;

import feign.Feign;
import feign.RequestLine;
import feign.jackson3.Jackson3Decoder;
import java.io.IOException;

// An application that reads a service's answer through a Feign client and its Jackson 3 decoder, with Jackson 2 also
// on its class path, as an application part way from one to the other has.
public final class Jackson3RatesApplication {

    private Jackson3RatesApplication() {
    }

    // The rates service, as a Feign client describes it.
    interface RatesService {
        @RequestLine("GET /rates")
        RatesApplication.Rates rates();
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final RatesApplication.Rates rates = Feign.builder().decoder(new Jackson3Decoder())
                .target(RatesService.class, LocalProfile.ratesUrl(arguments)).rates();
        Started.ifRates("Jackson3RatesApplication", rates == null ? null : rates.base,
                rates == null ? null : rates.rates);
    }
}
