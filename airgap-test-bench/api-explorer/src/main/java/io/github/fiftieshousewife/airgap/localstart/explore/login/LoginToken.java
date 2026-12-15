package io.github.fiftieshousewife.airgap.localstart.explore.login;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

// The login's token: sent from the moment it is taken in each header the application's filters read that the explorer
// doesn't send already, in place of the one taken before, and none once dropped; and the name of the response's field
// it came in
final class LoginToken {

    private final Collection<String> candidates;
    private final BiPredicate<String, String> keep;
    private final Set<String> headers = new LinkedHashSet<>();
    private final Set<String> tokensGiven = new LinkedHashSet<>();
    private String value;
    private String field = "";

    LoginToken(final Collection<String> candidates, final BiPredicate<String, String> keep) {
        this.candidates = candidates;
        this.keep = keep;
    }

    void took(final String token) {
        value = token;
        tokensGiven.add(token);
        candidates.stream().filter(header -> keep.test(header, token)).forEach(headers::add);
    }

    // No longer sent, as a request sending a token that has ended is denied, the login's own asks too; whether each
    // header was dropped, each tried whatever the last returned
    boolean dropped() {
        return headers.stream().map(header -> keep.test(header, null)).reduce(true, Boolean::logicalAnd);
    }

    // Sends the token a login again got, or else the one before, as a run left with none is denied everywhere; whether
    // it got one
    boolean renewed(final Optional<String> fresh) {
        took(fresh.orElse(value));
        return fresh.isPresent();
    }

    void cameIn(final String name) {
        field = name;
    }

    boolean isTaken() {
        return value != null;
    }

    boolean isSent() {
        return !headers.isEmpty();
    }

    Set<String> sentIn() {
        return headers;
    }

    String fieldName() {
        return field;
    }

    // Each token the application gave, oldest first
    Set<String> given() {
        return tokensGiven;
    }
}
