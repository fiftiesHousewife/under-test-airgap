package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import lombok.Builder;
import lombok.Value;

/**
 * How far path reading goes. Each limit reached is listed in the rules file, by its setting, so a person can raise it.
 *
 * <p>Past these, paths may be missing:
 * <ul>
 * <li>{@code paths}: the paths kept for one handler.</li>
 * <li>{@code callDepth}: the calls from the handler a method is followed at.</li>
 * <li>{@code deferredCalls}: the calls of a lambda or interface parameter a method keeps, to be read where its caller
 * gives them.</li>
 * <li>{@code deferredWays}: the ways to such a call kept with it.</li>
 * </ul>
 *
 * <p>Past these, a value is less exact, but no path is lost:
 * <ul>
 * <li>{@code ways}: the ways to an instruction listed; one more, a condition nothing decides, stands for the rest.</li>
 * <li>{@code termSize}: the nodes of a value put into a caller, each repeated part counted once; past it, its
 * conditions are dropped, then its largest parts become unknown.</li>
 * <li>{@code gatingDepth}: the merges inside a merge's conditions that keep their own conditions.</li>
 * <li>{@code valueDepth}: the values a value is built from, one inside another, before it is unknown.</li>
 * <li>{@code fieldHops}: the calls followed to find what a field holds, and {@code factoriesFollowed} the factory
 * methods among them before the hops count as used up.</li>
 * <li>{@code elementsHeld}: the elements of a list or map kept before it is unknown, a constant added past it
 * kept whatever their number.</li>
 * <li>{@code exceptionHops}: the constructors followed to find an exception's code.</li>
 * <li>{@code evaluationDepth}: the calls followed to work out a condition on constants, past which it is left
 * undecided.</li>
 * </ul>
 */
@Value
@Builder(toBuilder = true)
public class Limits {

    public static final Limits DEFAULTS = Limits.builder().build();
    private static final Map<String, ObjIntConsumer<LimitsBuilder>> SETTINGS = new LinkedHashMap<>();

    @Builder.Default
    int paths = 40_000;
    @Builder.Default
    int callDepth = 16;
    @Builder.Default
    int deferredCalls = 200;
    @Builder.Default
    int deferredWays = 2;
    @Builder.Default
    int ways = 16;
    @Builder.Default
    int termSize = 150;
    @Builder.Default
    int gatingDepth = 2;
    @Builder.Default
    int valueDepth = 30;
    @Builder.Default
    int fieldHops = 12;
    @Builder.Default
    int factoriesFollowed = 4;
    @Builder.Default
    int elementsHeld = 32;
    @Builder.Default
    int exceptionHops = 6;
    @Builder.Default
    int evaluationDepth = 8;

    static {
        SETTINGS.put("paths", LimitsBuilder::paths);
        SETTINGS.put("callDepth", LimitsBuilder::callDepth);
        SETTINGS.put("deferredCalls", LimitsBuilder::deferredCalls);
        SETTINGS.put("deferredWays", LimitsBuilder::deferredWays);
        SETTINGS.put("ways", LimitsBuilder::ways);
        SETTINGS.put("termSize", LimitsBuilder::termSize);
        SETTINGS.put("gatingDepth", LimitsBuilder::gatingDepth);
        SETTINGS.put("valueDepth", LimitsBuilder::valueDepth);
        SETTINGS.put("fieldHops", LimitsBuilder::fieldHops);
        SETTINGS.put("factoriesFollowed", LimitsBuilder::factoriesFollowed);
        SETTINGS.put("elementsHeld", LimitsBuilder::elementsHeld);
        SETTINGS.put("exceptionHops", LimitsBuilder::exceptionHops);
        SETTINGS.put("evaluationDepth", LimitsBuilder::evaluationDepth);
    }

    /**
     * @param text settings separated by white space or commas, each {@code name=value}, such as {@code ways=32}
     * @return the defaults with those settings changed
     * @throws IllegalArgumentException where a setting has no such name or no whole number
     */
    public static Limits of(final String text) {
        final LimitsBuilder builder = DEFAULTS.toBuilder();
        Arrays.stream(text.trim().split("[\\s,]+"))
                .filter(s -> !s.isEmpty())
                .forEach(s -> set(builder, s));
        return builder.build();
    }

    private static void set(final LimitsBuilder builder, final String setting) {
        final String[] parts = setting.split("=", 2);
        final ObjIntConsumer<LimitsBuilder> setter = SETTINGS.get(parts[0]);
        if (setter == null || parts.length < 2) {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "path reading has no limit %s: give name=value, the names being %s", setting, SETTINGS.keySet()));
        }
        setter.accept(builder, Integer.parseInt(parts[1]));
    }

    /** @return what a person is told of a limit reached: the setting, its value, and what was lost there */
    public static String reached(final String setting, final int value, final String lost) {
        return String.format(Locale.ROOT, "%s %d reached: %s", setting, value, lost);
    }
}
