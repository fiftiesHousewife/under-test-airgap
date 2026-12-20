package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.text.NumberFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public class Parsing {

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (Kind.fromCode(body.get("kind").getAsInt()) == null) {
            throw new IllegalArgumentException("kind.invalid");
        }
        if (amount(body) > 1000) {
            throw new IllegalArgumentException("amount.too.large");
        }
        date(body);
    }

    private static int amount(final JsonObject body) {
        try {
            return amount(body.get("amount").getAsString(), body.get("locale").getAsString());
        } catch (ParseException notANumber) {
            throw new IllegalArgumentException("amount.invalid", notANumber);
        }
    }

    private static void date(final JsonObject body) {
        try {
            LocalDate.parse(body.get("date").getAsString(),
                    DateTimeFormatter.ofPattern(body.get("dateFormat").getAsString(), Locale.ENGLISH));
        } catch (DateTimeParseException notADate) {
            throw new IllegalArgumentException("date.invalid", notADate);
        }
    }

    public static int amount(final String text, final String locale) throws ParseException {
        return NumberFormat.getInstance(Locale.forLanguageTag(locale)).parse(text).intValue();
    }

    public enum Kind {
        LOAN(1),
        SAVINGS(2);

        private final int code;

        Kind(final int code) {
            this.code = code;
        }

        public static Kind fromCode(final int code) {
            for (final Kind each : values()) {
                if (each.code == code) {
                    return each;
                }
            }
            return null;
        }
    }
}
