package io.github.fiftieshousewife.airgap.testbench.explore.lending;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// As a lending application checks a loan that names a group: the group exists, and the loan's client is one of its
// members, else the loan breaks a rule of the domain
final class GroupMembers {

    private final Lending lending;

    GroupMembers(final Lending lending) {
        this.lending = lending;
    }

    Optional<Response> broken(final Map<?, ?> body, final long client) throws IOException {
        final Optional<Long> group = BodyValues.wholeNumber(body, "groupId");
        if (!group.isPresent()) {
            return Optional.empty();
        }
        if (lending.found("SELECT id FROM m_group WHERE id = ?", "m_group", group.get()).isEmpty()) {
            return Optional.of(Response.missing("Group", group.get()));
        }
        final boolean member = lending.found("SELECT group_id FROM m_group_client WHERE client_id = ?",
                "m_group_client", client).stream()
                .anyMatch(row -> group.get().equals(((Number) row.get("m_group_client.group_id")).longValue()));
        return member ? Optional.empty() : Optional.of(Response.ruleBroken(String.format(Locale.ROOT,
                "Client with identifier %d is not in Group with identifier %d", client, group.get())));
    }
}
