package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Every keyword a rule can hold, each with its kind: {@link #of} finds one by its keyword. */
public enum RuleKind {
    ENUM("enum", new ClosedSet()),
    EXAMPLES("examples", Joined.toTry()),
    NOT("not", Joined.refused()),
    NOT_TAKEN("notTaken"),
    REQUIRED("required", new Required()),
    TYPE("type", new Typed()),
    FORMAT("format", new Format()),
    MINIMUM("minimum", Bound.lower(Bound.Measure.NUMBER, false)),
    MAXIMUM("maximum", Bound.upper(Bound.Measure.NUMBER, false)),
    EXCLUSIVE_MINIMUM("exclusiveMinimum", Bound.lower(Bound.Measure.NUMBER, true)),
    EXCLUSIVE_MAXIMUM("exclusiveMaximum", Bound.upper(Bound.Measure.NUMBER, true)),
    MIN_LENGTH("minLength", Bound.lower(Bound.Measure.LENGTH, false)),
    MAX_LENGTH("maxLength", Bound.upper(Bound.Measure.LENGTH, false)),
    MIN_ITEMS("minItems", Bound.lower(Bound.Measure.ITEMS, false)),
    MAX_ITEMS("maxItems", Bound.upper(Bound.Measure.ITEMS, false)),
    PATTERN("pattern", new Matching()),
    REFERENCES("references"),
    SAME_AS("sameAs", new SameAs()),
    PARSED_WITH("parsedWith"),
    OTHER("");

    private static final Map<String, RuleKind> BY_KEYWORD = Collections.unmodifiableMap(Arrays.stream(values())
            .collect(Collectors.toMap(RuleKind::keyword, Function.identity())));
    private final String word;
    private final Kind meaning;

    RuleKind(final String word) {
        this(word, new Other());
    }

    RuleKind(final String word, final Kind meaning) {
        this.word = word;
        this.meaning = meaning;
    }

    /**
     * @param keyword a rule's keyword
     * @return its constant; {@link #OTHER} for a keyword no constant holds
     */
    public static RuleKind of(final String keyword) {
        return BY_KEYWORD.getOrDefault(keyword, OTHER);
    }

    /** @return the keyword, as a rule holds it */
    public String keyword() {
        return word;
    }

    /** @return what the keyword means */
    public Kind kind() {
        return meaning;
    }
}
