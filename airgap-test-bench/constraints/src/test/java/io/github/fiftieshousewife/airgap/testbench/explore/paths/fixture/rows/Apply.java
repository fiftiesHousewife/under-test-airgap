package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.text.NumberFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class Apply {

    private static final long MOST_RATE = 100;

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        checkAmount(body);
        checkRateSent(body);
        checkRate(body);
        checkDates(body);
        checkNamed(body);
        checkTotal(body);
        checkFees(body);
        checkStart(body);
        return Collections.singletonList(body);
    }

    private static void checkNamed(final JsonObject body) {
        if (textOf(body, "name") == null) {
            throw new IllegalArgumentException("name.required");
        }
        checkCurrency(body);
    }

    private static void checkCurrency(final JsonObject body) {
        if (body.has("rate") && textOf(body, "currency") == null) {
            throw new IllegalArgumentException("currency.required.with.rate");
        }
    }

    private static void checkTotal(final JsonObject body) {
        if (body.has("total")) {
            parseNumber(body.get("total").getAsString(), body.get("locale").getAsString());
        }
    }

    private static void parseNumber(final String text, final String locale) {
        try {
            NumberFormat.getInstance(Locale.forLanguageTag(locale)).parse(text);
        } catch (ParseException notANumber) {
            throw new IllegalArgumentException("total.not.a.number", notANumber);
        }
    }

    private static void checkFees(final JsonObject body) {
        if (body.has("fees")) {
            body.getAsJsonArray("fees").forEach(Apply::checkFee);
        }
    }

    private static void checkFee(final JsonElement fee) {
        if (fee.getAsJsonObject().get("amount").getAsLong() < 0) {
            throw new IllegalArgumentException("fee.amount.negative");
        }
    }

    private static void checkStart(final JsonObject body) {
        if (body.has("start")) {
            parseDate(body.get("start").getAsString(), body.get("dateFormat").getAsString(),
                    body.get("locale").getAsString());
        }
    }

    private static void parseDate(final String text, final String pattern, final String locale) {
        try {
            LocalDate.parse(text, DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(locale)));
        } catch (IllegalArgumentException | DateTimeParseException notADate) {
            throw new IllegalArgumentException("start.not.a.date", notADate);
        }
    }

    private static String textOf(final JsonObject body, final String field) {
        return body.has(field) ? body.get(field).getAsString().trim() : null;
    }

    private static void checkAmount(final JsonObject body) {
        if (!body.has("amount")) {
            throw new IllegalArgumentException("amount.required");
        }
        if (body.get("amount").getAsLong() <= 0) {
            throw new IllegalArgumentException("amount.positive");
        }
    }

    private static void checkRateSent(final JsonObject body) {
        if (body.has("fixed") && !body.has("rate")) {
            throw new IllegalArgumentException("rate.required.when.fixed");
        }
    }

    private static void checkRate(final JsonObject body) {
        if (body.has("rate") && body.get("rate").getAsLong() > MOST_RATE) {
            throw new IllegalArgumentException("rate.too.high");
        }
    }

    private static void checkDates(final JsonObject body) {
        if (body.has("start") && body.has("end") && isAfter(body.get("start"), body.get("end"))) {
            throw new IllegalArgumentException("start.after.end");
        }
    }

    private static boolean isAfter(final JsonElement start, final JsonElement end) {
        return start.getAsLong() > end.getAsLong();
    }
}
