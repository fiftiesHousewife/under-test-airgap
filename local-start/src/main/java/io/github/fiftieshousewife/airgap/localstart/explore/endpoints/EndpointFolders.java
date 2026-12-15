package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import java.util.Locale;
import java.util.regex.Pattern;

// The name of a POST endpoint's folder: POST /api/loans/{loanId}/charges gives post-api-loans-loanid-charges
final class EndpointFolders {

    private static final Pattern NOT_PLAIN = Pattern.compile("[^a-z0-9]+");
    private static final Pattern ENDS = Pattern.compile("^-|-$");

    private EndpointFolders() {
    }

    static String name(final String endpoint) {
        return ENDS.matcher(NOT_PLAIN.matcher(endpoint.toLowerCase(Locale.ROOT)).replaceAll("-")).replaceAll("");
    }
}
