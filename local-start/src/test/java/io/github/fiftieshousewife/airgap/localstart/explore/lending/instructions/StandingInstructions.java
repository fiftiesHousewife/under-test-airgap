package io.github.fiftieshousewife.airgap.localstart.explore.lending.instructions;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Standing instructions, as an application whose request class Bean Validation checks: each value outside its range
// a 400 naming the field by its path in the request, as the document's minimum, maximum and lengths say, and the
// document gives no example; and the day of the month it recurs on read with the pattern and locale sent beside it
public final class StandingInstructions {

    private static final String INSERT = "INSERT INTO m_standing_instruction (from_account_type, instruction_type,"
            + " amount, name) VALUES (?, ?, ?, ?)";
    private static final String PREFIX = "org.apache.fineract.portfolio.account.standinginstruction.";
    private static final Map<String, String> RANGES = Map.of("fromAccountType", "from-account-type.range",
            "instructionType", "instruction-type.range");
    private static final List<String> IN_RANGE = List.of("1", "2");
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
                errors.add(error(field, code));
            }
        });
        final BigDecimal amount = body.get("amount") == null ? BigDecimal.ZERO
                : new BigDecimal(String.valueOf(body.get("amount")));
        final String name = String.valueOf(body.get("name"));
        outOfLimits(errors, amount, name);
        monthDay(errors, body);
        return errors.isEmpty() ? made(List.of(body.get("fromAccountType"), body.get("instructionType"), amount, name))
                : Response.invalid(errors);
    }

    private static void outOfLimits(final List<Map<String, Object>> errors, final BigDecimal amount,
            final String name) {
        if (amount.signum() <= 0) {
            errors.add(error("amount", "amount.positive"));
        }
        if (name.length() > 4) {
            errors.add(error("name", "name.size"));
        }
    }

    // The day of the month it recurs on, read with the pattern and locale sent beside it
    private static void monthDay(final List<Map<String, Object>> errors, final Map<?, ?> body) {
        try {
            final Locale locale = Locale.forLanguageTag(String.valueOf(body.get("locale")));
            MonthDay.parse(String.valueOf(body.get("recurrenceOnMonthDay")),
                    DateTimeFormatter.ofPattern(String.valueOf(body.get("monthDayFormat")), locale));
        } catch (DateTimeParseException | IllegalArgumentException unread) {
            final Map<String, Object> error = error("recurrenceOnMonthDay", "month-day.invalid");
            error.put("developerMessage", "The parameter 'recurrenceOnMonthDay' is not a valid month and day for the"
                    + " given 'monthDayFormat' and 'locale'");
            errors.add(error);
        }
    }

    private static Map<String, Object> error(final String field, final String code) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", "create.creationRequest." + field);
        error.put("userMessageGlobalisationCode", PREFIX + code);
        error.put("developerMessage", String.format(Locale.ROOT, "The parameter '%s' is out of its range", field));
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
