package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Every keyword a rule can hold, each with its kind: {@link #of} finds one by its keyword. */
public enum Kinds {
    ENUM("enum"),
    EXAMPLES("examples"),
    NOT("not"),
    NOT_TAKEN("notTaken"),
    REQUIRED("required"),
    TYPE("type"),
    FORMAT("format"),
    MINIMUM("minimum"),
    MAXIMUM("maximum"),
    EXCLUSIVE_MINIMUM("exclusiveMinimum"),
    EXCLUSIVE_MAXIMUM("exclusiveMaximum"),
    MIN_LENGTH("minLength"),
    MAX_LENGTH("maxLength"),
    MIN_ITEMS("minItems"),
    MAX_ITEMS("maxItems"),
    PATTERN("pattern"),
    REFERENCES("references"),
    SAME_AS("sameAs"),
    PARSED_WITH("parsedWith"),
    OTHER("");

    private static final Map<String, Kinds> BY_KEYWORD = Collections.unmodifiableMap(Arrays.stream(values())
            .collect(Collectors.toMap(Kinds::keyword, Function.identity())));
    private final String word;
    private final Kind meaning;

    Kinds(final String word) {
        this.word = word;
        this.meaning = new Other();
    }

    /**
     * @param keyword a rule's keyword
     * @return its constant; {@link #OTHER} for a keyword no constant holds
     */
    public static Kinds of(final String keyword) {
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
