package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import java.util.Optional;

// A check that throws from inside a lambda, as a validator often does
public final class MemberValidator {

    private MemberValidator() {
    }

    public static void validate(final Member member) {
        Optional.ofNullable(member).ifPresent(each -> {
            if (each.isNotActive()) {
                throw new MemberNotActiveException();
            }
        });
    }

    public static void validateChild(final Member member) {
        if (member.isNotActive()) {
            if (member.isChild()) {
                throw new MemberNotActiveException();
            }
        }
    }
}
