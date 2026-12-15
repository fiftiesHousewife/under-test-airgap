package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading;

import java.util.Map;

// A request's currency checked against its account's on one line, as an application that looks both up does: the
// account by the id the request names, the currency by the code it names, through a lookup that may find none. The
// tests name the line it throws at
public final class Transfers {

    private Transfers() {
    }

    public static boolean sameCurrency(final Command command, final Map<String, Command> accounts,
            final Map<String, String> currencies) {
        final Command account = accounts.get(command.stringValueOfParameterNamed("accountId"));
        final String requestCurrency = currencies.get(command.stringValueOfParameterNamed("currency"));
        return account.stringValueOfParameterNamed("currency").equals(requestCurrency.trim());
    }
}
