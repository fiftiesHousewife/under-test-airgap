package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TriedRules;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A lending application's loan create, its fields as its API document lists them, and the outcomes of its tries
public final class LoanCreate {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final Map<String, String> ROWS = new HashMap<>();

    static {
        ROWS.put("m_product_loan", "1");
        ROWS.put("acc_gl_account", "1");
        ROWS.put("m_loan_originator", "a1");
    }

    private LoanCreate() {
    }

    public static Field field(final String name, final String type, final String example) {
        return Field.builder().name(name).type(type).example(example).build();
    }

    public static Map<String, Field> fields(final Field... extra) {
        final List<Field> all = Arrays.asList(field("productId", "integer", null), field("groupId", "integer", null),
                field("externalId", "string", null), field("locale", "string", "en_GB"),
                field("dateFormat", "string", "dd MMMM yyyy"), field("submittedOnDate", "string", "20 September 2011"),
                field("enableDownPayment", "boolean", "false"));
        final Map<String, Field> byName = new LinkedHashMap<>();
        all.forEach(each -> byName.put(each.getName(), each));
        Arrays.stream(extra).forEach(each -> byName.put(each.getName(), each));
        return byName;
    }

    public static CreateTries tries(final Map<String, Field> fields) {
        return new CreateTries(fields, lookup -> Optional.ofNullable(ROWS.get(lookup.getTable())),
                new FirstBodies(new UniqueValueMarkers(), TODAY, "test").of("POST /loans", fields.values()));
    }

    // The tries after the outcome, read first as RequestedCreate reads a try (see TriedRules), so what its message
    // lists reaches the tries through a create's model
    public static Next afterRead(final CreateTries tries, final TryOutcome outcome) {
        return tries.after(new TriedRules(new CreateRules(), "POST /loans", (ignored, ignoredPaths) -> List.of())
                .added(outcome, Map.of(), tries));
    }

    public static TryOutcome failed(final int status, final String text, final Lookup... lookups) {
        return TryOutcome.builder().status(status).text(text).lookups(Arrays.asList(lookups)).build();
    }

    public static Lookup reference(final String table, final String value) {
        return Lookup.builder().table(table).column("id").value(value).referred(true).build();
    }

}
