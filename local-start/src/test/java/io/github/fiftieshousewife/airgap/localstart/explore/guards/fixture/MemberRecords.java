package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import java.util.ArrayList;
import java.util.List;

// A validator that records a failure's code when a check fails, and throws for every failure recorded once all its
// checks are made, so the check is in a method the exception's frame isn't
public final class MemberRecords {

    private final List<String> failures = new ArrayList<>();

    public void validate(final Member member, final String name) {
        check(member, name);
        throwIfFailed();
    }

    private void check(final Member member, final String name) {
        if (!name.equals(member.getName()) || member.isNotActive()) {
            failures.add("not.an.active.member");
        }
    }

    private void throwIfFailed() {
        if (!failures.isEmpty()) {
            throw new MemberNotActiveException();
        }
    }
}
