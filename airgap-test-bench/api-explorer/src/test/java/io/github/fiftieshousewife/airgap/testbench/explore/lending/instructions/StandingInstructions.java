package io.github.fiftieshousewife.airgap.testbench.explore.lending.instructions;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Standing instructions, as an application whose request class Bean Validation checks: each value outside its range
// a 400 naming the field by its path in the request, as the document's minimum, maximum and lengths say, and the
// document gives no example; the day of the month it recurs on and the date it is valid from, each read with the
// pattern and locale sent beside it; and the date it is valid from no later than the scheme's last day, a 400 that
// names no field
public final class StandingInstructions {

    private static final String INSERT = "INSERT INTO m_standing_instruction (from_account_type, instruction_type,"
            + " amount, name) VALUES (?, ?, ?, ?)";
    private static final String PREFIX = "example.lending.standinginstruction.";
    private static final Map<String, String> RANGES = Map.of("fromAccountType", "from-account-type.range",
            "instructionType", "instruction-type.range");
    private static final List<String> IN_RANGE = List.of("1", "2");
    private static final LocalDate SCHEME_ENDS = LocalDate.of(2026, 6, 30);
    private final LendingTables tables;
    private final LendingRecord record;

    StandingInstructions(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new StandingInstructions(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final List<Map<String, Object>> errors = new ArrayList<>();
        RANGES.forEach((field, code) -> {
            if (!IN_RANGE.contains(String.valueOf(body.get(field)).replace(".0", ""))) {
                errors.add(error(field, code, String.format(Locale.ROOT, "The parameter '%s' is out of its range",
                        field)));
            }
        });
        final BigDecimal amount = body.get("amount") == null ? BigDecimal.ZERO
                : new BigDecimal(String.valueOf(body.get("amount")));
        final String name = String.valueOf(body.get("name"));
        outOfLimits(errors, amount, name);
        monthDay(errors, body);
        if (!errors.isEmpty()) {
            return Response.invalid(errors);
        }
        return withinTheScheme(body) ? made(List.of(body.get("fromAccountType"), body.get("instructionType"), amount,
                name)) : Response.json(400, Map.of("error", "Malformed request"));
    }

    private boolean withinTheScheme(final Map<?, ?> body) throws IOException {
        final LocalDate from = LocalDate.parse(String.valueOf(body.get("validFrom")),
                DateTimeFormatter.ofPattern(String.valueOf(body.get("dateFormat")),
                        Locale.forLanguageTag(String.valueOf(body.get("locale")))));
        return !record.comparisons().isAfter("getValidFrom", from, SCHEME_ENDS);
    }

    private static void outOfLimits(final List<Map<String, Object>> errors, final BigDecimal amount,
            final String name) {
        if (amount.signum() <= 0) {
            errors.add(error("amount", "amount.positive", "The parameter 'amount' must be positive"));
        }
        if (name.length() > 4) {
            errors.add(error("name", "name.size", "The parameter 'name' is too long"));
        }
    }

    // The day of the month it recurs on, and the date it is valid from, read with the patterns and locale sent
    private static void monthDay(final List<Map<String, Object>> errors, final Map<?, ?> body) {
        if (!reads(body, "recurrenceOnMonthDay", "monthDayFormat")) {
            errors.add(error("recurrenceOnMonthDay", "month-day.invalid", "The parameter 'recurrenceOnMonthDay' is"
                    + " not a valid month and day for the given 'monthDayFormat' and 'locale'"));
        }
        if (!reads(body, "validFrom", "dateFormat")) {
            errors.add(error("validFrom", "valid-from.invalid", "The parameter 'validFrom' is mandatory and must be"
                    + " a valid date"));
        }
    }

    private static boolean reads(final Map<?, ?> body, final String field, final String patternField) {
        try {
            final Locale locale = Locale.forLanguageTag(String.valueOf(body.get("locale")));
            DateTimeFormatter.ofPattern(String.valueOf(body.get(patternField)), locale)
                    .parse(String.valueOf(body.get(field)));
            return true;
        } catch (DateTimeParseException | IllegalArgumentException unread) {
            return false;
        }
    }

    private static Map<String, Object> error(final String field, final String code, final String message) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", "create.creationRequest." + field);
        error.put("userMessageGlobalisationCode", PREFIX + code);
        error.put("developerMessage", message);
        return error;
    }

    private Response made(final List<Object> values) throws IOException {
        try {
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("from_account_type", values.get(0));
            row.put("instruction_type", values.get(1));
            row.put("amount", values.get(2));
            row.put("name", values.get(3));
            final long id = tables.insert("m_standing_instruction", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }
}
