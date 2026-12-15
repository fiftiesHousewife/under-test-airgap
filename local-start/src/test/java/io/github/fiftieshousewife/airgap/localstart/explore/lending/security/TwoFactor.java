package io.github.fiftieshousewife.airgap.localstart.explore.lending.security;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.IOException;
import java.util.Optional;

// Two-factor login, as an application whose setting turns it on: its resource, which reads each request's query and
// passes it to its service (see MailedCodes), and its filter before every other request (see TokenFilter), the
// route that invalidates an access token, as a logout does, among them
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class TwoFactor {

    private final ThrownRecord thrown;
    private final Codes codes;
    private final TokenFilter filter;

    public TwoFactor(final LendingTables tables, final LendingRecord record) {
        this.thrown = new ThrownRecord(record.folder().resolve("calls-sql.jsonl"));
        this.codes = new MailedCodes(tables, record);
        this.filter = new TokenFilter(tables, record);
    }

    // The response to a two-factor request, or to a request the filter stops; none for one it lets through
    public Optional<Response> answer(final String path, final HttpExchange exchange) throws IOException {
        try {
            if ("/api/twofactor".equals(path)) {
                return Optional.of(codes.requested(QueryValues.of(exchange, "deliveryMethod")));
            }
            if ("/api/twofactor/validate".equals(path)) {
                return Optional.of(codes.validated(QueryValues.of(exchange, "token")));
            }
            filter.check(exchange);
            if ("/api/twofactor/invalidate".equals(path)) {
                return Optional.of(codes.invalidated(String.valueOf(BodyValues.of(exchange).get("token"))));
            }
            return Optional.empty();
        } catch (Response.Rejected rejected) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), rejected);
            return Optional.of(rejected.response());
        }
    }

}
