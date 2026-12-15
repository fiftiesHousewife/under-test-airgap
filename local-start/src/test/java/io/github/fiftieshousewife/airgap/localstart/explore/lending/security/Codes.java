package io.github.fiftieshousewife.airgap.localstart.explore.lending.security;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;

// The service two-factor login's resource calls, as an application's resource calls a service through its interface
interface Codes {

    Response requested(String deliveryMethodName) throws IOException;

    Response invalidated(String accessToken) throws IOException;

    Response validated(String otpToken) throws IOException;
}
