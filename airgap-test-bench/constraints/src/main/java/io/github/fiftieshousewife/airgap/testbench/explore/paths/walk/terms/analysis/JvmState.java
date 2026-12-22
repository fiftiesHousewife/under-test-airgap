package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.nio.charset.Charset;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.BiFunction;
import org.objectweb.asm.Type;

/**
 * Puts the settings of the application's JVM in place of each read of them in a condition, so a judge in another JVM
 * computes what the application would: the default locale, for formats or for display, as the locale of its language
 * tag; the default time zone and charset by name; a system property's value, its default where it is not set, and
 * the line separator. A read of a setting not given, of a property whose value was hidden or of any property where
 * none were recorded, of a property read as a number or a truth value, of an environment variable, or of what
 * changes as the application runs, the clock and random values, becomes unknown, so the condition it is in stays
 * undecided. Each part is put in place once, however often a term shares it.
 */
public final class JvmState {

    private static final Map<String, BiFunction<JvmState, CallTo, Term>> READS = new HashMap<>();
    private static final Map<String, String> CATEGORIES = new HashMap<>();
    private static final CallTo LOCALE_OF_TAG = made(Locale.class, "forLanguageTag");
    private static final CallTo TIME_ZONE = made(TimeZone.class, "getTimeZone");
    private static final CallTo ZONE = made(ZoneId.class, "of");
    private static final CallTo CHARSET = made(Charset.class, "forName");

    private final Map<String, String> settings;
    private final Map<String, String> properties;
    private final Set<String> hidden;
    private final Map<Term, Term> byPart = new IdentityHashMap<>();

    static {
        CATEGORIES.put("FORMAT", "formatLocale");
        CATEGORIES.put("DISPLAY", "displayLocale");
        read(Locale.class, "getDefault", JvmState::locale);
        read(TimeZone.class, "getDefault", (s, ignoredCall) -> s.named("timeZone", TIME_ZONE));
        read(ZoneId.class, "systemDefault", (s, ignoredCall) -> s.named("timeZone", ZONE));
        read(Charset.class, "defaultCharset", (s, ignoredCall) -> s.named("charset", CHARSET));
        read(System.class, "getProperty", JvmState::property);
        read(System.class, "lineSeparator", (s, ignoredCall) -> s.propertyValue("line.separator"));
        UnrecordedReads.ALL.forEach(read -> READS.put(read, (ignoredState, ignoredCall) -> new Unknown(read)));
    }

    /**
     * @param settings the JVM's settings by name: locale, formatLocale, displayLocale, timeZone and charset
     * @param properties each system property set, by name, with its value
     * @param hidden the names of the properties set whose values were hidden or changed when they were recorded
     */
    public JvmState(final Map<String, String> settings, final Map<String, String> properties,
            final Set<String> hidden) {
        this.settings = new HashMap<>(settings);
        this.properties = properties == null ? null : new HashMap<>(properties);
        this.hidden = new HashSet<>(hidden);
    }

    /** @return the state where none of the JVM's settings were recorded */
    public static JvmState unknown() {
        return new JvmState(Collections.emptyMap(), null, Collections.emptySet());
    }

    /** @return the condition with each read of the JVM's settings in it put in its place */
    public Condition applied(final Condition c) {
        return c == null ? null : c.on(applied(c.getLeft()), applied(c.getRight()));
    }

    private Term applied(final Term t) {
        if (t == null) {
            return null;
        }
        final Term known = byPart.get(t);
        if (known != null) {
            return known;
        }
        final Term out = t instanceof Shared ? applied(((Shared) t).whole()) : read(t.withParts(this::applied));
        byPart.put(t, out);
        return out;
    }

    private Term read(final Term t) {
        if (!(t instanceof CallTo) || ((CallTo) t).getReceiver() != null) {
            return t;
        }
        final CallTo c = (CallTo) t;
        final BiFunction<JvmState, CallTo, Term> read = READS.get(c.getOwner() + "." + c.getName());
        return read == null ? t : read.apply(this, c);
    }

    private Term locale(final CallTo c) {
        if (c.getArguments().isEmpty()) {
            return named("locale", LOCALE_OF_TAG);
        }
        final Term category = c.getArguments().get(0);
        final String field = category instanceof StaticRead ? ((StaticRead) category).getField() : "";
        return named(CATEGORIES.getOrDefault(field, ""), LOCALE_OF_TAG);
    }

    // The library's call that makes the setting's value from its name, as a judge can run it
    private Term named(final String setting, final CallTo making) {
        final String value = settings.get(setting);
        return value == null ? new Unknown(setting) : making.toBuilder()
                .arguments(Collections.singletonList(new Const(value)))
                .build();
    }

    private static void read(final Class<?> owner, final String name, final BiFunction<JvmState, CallTo, Term> f) {
        READS.put(UnrecordedReads.call(owner, name), f);
    }

    private static CallTo made(final Class<?> owner, final String name) {
        return CallTo.builder()
                .owner(Type.getInternalName(owner))
                .name(name)
                .descriptor(Type.getMethodDescriptor(Type.getType(owner), Type.getType(String.class)))
                .arguments(Collections.emptyList())
                .build();
    }

    // A property's value, or where it is not set the default the call gives, else null
    private Term property(final CallTo c) {
        final Term key = c.getArguments().get(0);
        if (!(key instanceof Const)) {
            return new Unknown("property");
        }
        final Term value = propertyValue(String.valueOf(((Const) key).getValue()));
        final boolean notSet = value instanceof Const && ((Const) value).getValue() == null;
        return notSet && c.getArguments().size() > 1 ? c.getArguments().get(1) : value;
    }

    // The property's value as recorded, null where it is not set, unknown where it was hidden or none were recorded
    private Term propertyValue(final String name) {
        if (properties == null || hidden.contains(name)) {
            return new Unknown("property");
        }
        return new Const(properties.get(name));
    }
}
