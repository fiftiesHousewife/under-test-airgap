package io.github.fiftieshousewife.airgap.localstart.explore.lending.security;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// The filter two-factor login puts before every other request, as a security filter chain's is: a request without
// the access token in its header is denied with a 403, and so is one whose token no row holds
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class TokenFilter extends Filter {

    private static final String FOUND = "SELECT * FROM m_tfa_token WHERE token = ?";
    private final LendingTables tables;
    private final LendingRecord record;

    TokenFilter(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    @Override
    public void doFilter(final HttpExchange exchange, final Chain chain) throws IOException {
        check(exchange);
        chain.doFilter(exchange);
    }

    @Override
    public String description() {
        return "Two-factor access token";
    }

    void check(final HttpExchange exchange) throws IOException {
        final String token = exchange.getRequestHeaders().getFirst("Lending-TFA-Token");
        if (token == null) {
            throw new Response.Rejected(Response.ruleBroken("Access Denied"), new SecurityException("Access Denied"));
        }
        held(token);
    }

    private void held(final String token) throws IOException {
        try {
            final List<Map<String, Object>> found = tables.query(FOUND, "m_tfa_token", token);
            record.query(FOUND, Collections.singletonList(token), found);
            if (found.isEmpty()) {
                throw new Response.Rejected(Response.ruleBroken("Invalid two-factor access token provided"),
                        new SecurityException("Invalid two-factor access token provided"));
            }
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }
}
