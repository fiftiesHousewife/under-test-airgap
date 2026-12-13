package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing;

import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading.Command;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading.Settings;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

// Code that passes a value read by name to a method that fails on it: a helper given the value, a lambda that captures
// it, a method of the JDK given it, a method a framework calls with a value it binds, and a value a helper read
// and returned. The tests name the lines
public final class Passing {

    private Passing() {
    }

    public static boolean hook(final Command command) {
        return assembled(command.settings().child("config"));
    }

    static boolean assembled(final Settings config) {
        return config.hashCode() > 0;
    }

    public static String template(final Command command) {
        return typeOf(command.integerValueOfParameterNamed("typeId"));
    }

    static String typeOf(final Integer typeId) {
        return Optional.of(1).map(ignored -> typeId.toString()).get();
    }

    public static TimeUnit unit(final Command command) {
        return TimeUnit.valueOf(command.stringValueOfParameterNamed("unit"));
    }

    public static long report(@QueryParam("creditBureauId") final Long creditBureauId) {
        return creditBureauId.longValue();
    }

    public static String language(final Command command) {
        final Locale locale = localeOf(command);
        return locale.getLanguage();
    }

    static Locale localeOf(final Command command) {
        return parsedLocale(command);
    }

    private static Locale parsedLocale(final Command command) {
        final String text = command.stringValueOfParameterNamed("locale");
        return text == null ? null : Locale.forLanguageTag(text);
    }

    public static boolean hookFromRequest(final HookRequest request) {
        return assembled(request.getConfig());
    }

    public static boolean hookFromElement(final HookRequest request) {
        return assembled(request.getAsSettings());
    }

    public static TimeUnit unitNamed(final Command command) {
        return unitOf(command.stringValueOfParameterNamed("unit"));
    }

    static TimeUnit unitOf(final String unit) {
        return TimeUnit.valueOf(unit);
    }

    public static TimeUnit unitFrom(final Command command) {
        return unitWithOrdinal(command.integerValueOfParameterNamed("ordinal"));
    }

    static TimeUnit unitWithOrdinal(final Integer ordinal) {
        return Arrays.stream(TimeUnit.values()).filter(unit -> unit.ordinal() == ordinal.intValue()).findFirst().get();
    }
}
