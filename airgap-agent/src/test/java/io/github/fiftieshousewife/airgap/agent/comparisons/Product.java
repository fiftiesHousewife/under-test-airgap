package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

// An entity that checks itself as an application's does, each check kept as a comparison once its class is rewritten:
// its own field compared with text, a list's size with a number, a number ordered with a bound, a branch on a getter,
// an enum's constants by name and by place, a remainder against zero, and a null check
public final class Product {

    private static final LocalDate OPENED = LocalDate.of(2026, 1, 1);
    private final String strategyCode;
    private final List<String> allocations;
    private final boolean active;

    public Product(final String strategyCode, final List<String> allocations, final boolean active) {
        this.strategyCode = strategyCode;
        this.allocations = new ArrayList<>(allocations);
        this.active = active;
    }

    public List<String> failures(final String entity, final int place) {
        final List<String> failures = new ArrayList<>();
        if (!strategyCode.equals("advanced-strategy")) {
            failures.add("strategy");
        }
        if (allocations.size() != 12) {
            failures.add("allocations");
        }
        if (isActive()) {
            failures.add("active");
        }
        failures.add(kind(entity));
        failures.add(placed(place));
        return failures;
    }

    public String dated(final LocalDate submittedOn, final Date approvedOn) {
        if (submittedOn.isBefore(OPENED)) {
            return "submitted";
        }
        return approvedOn.after(new Date(0)) ? "" : "approved";
    }

    public String ranked(final BigDecimal amount, final String code) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return "amount";
        }
        return code.compareToIgnoreCase("M") < 0 ? "code" : "";
    }

    public String counted(final int count) {
        return count < 1 ? "count" : "";
    }

    public String multiple(final int period, final int term) {
        return period % term == 0 ? "" : "multiple";
    }

    public String required(final String clientId) {
        return clientId == null ? "client" : "";
    }

    public String checked(final String clientId) {
        return isActive() || clientId != null ? "" : "client";
    }

    public String typed(final String entity) {
        return kind(entity);
    }

    public String guarded(final String entity) {
        try {
            return strictKind(entity);
        } catch (IllegalArgumentException unknown) {
            return kind(entity);
        }
    }

    public boolean isActive() {
        return active;
    }

    private static String kind(final String entity) {
        try {
            return Enum.valueOf(Kind.class, entity).name();
        } catch (IllegalArgumentException unknown) {
            return "kind";
        }
    }

    private static String strictKind(final String entity) {
        return Enum.valueOf(Kind.class, entity).name();
    }

    private static String placed(final int place) {
        try {
            return Kind.values()[place].name();
        } catch (ArrayIndexOutOfBoundsException outside) {
            return "place";
        }
    }

    public enum Kind {
        CLIENT, GROUP
    }
}
