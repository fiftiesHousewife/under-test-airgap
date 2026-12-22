package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import java.util.HashMap;
import java.util.Map;

/** The JDK's methods that parse a text as a value, each failing with an exception where the text isn't one. */
public final class TextParses {

    private static final String NUMBER = "number";
    private static final String DATE = "date";
    private static final Map<String, String> KINDS = new HashMap<>();
    private static final Map<String, String> THROWN = new HashMap<>();

    static {
        for (final String boxed : new String[] {"Long", "Integer", "Double", "Short", "Float"}) {
            KINDS.put("java/lang/" + boxed + ".valueOf", NUMBER);
            KINDS.put("java/lang/" + boxed + ".parse" + ("Integer".equals(boxed) ? "Int" : boxed), NUMBER);
        }
        KINDS.put("java/math/BigDecimal.<init>", NUMBER);
        KINDS.put("java/math/BigInteger.<init>", NUMBER);
        KINDS.put("java/time/LocalDate.parse", DATE);
        KINDS.put("java/time/LocalDateTime.parse", DATE);
        KINDS.put("java/time/LocalTime.parse", DATE);
        KINDS.put("java/util/UUID.fromString", "uuid");
        THROWN.put(NUMBER, "java/lang/NumberFormatException");
        THROWN.put(DATE, "java/time/format/DateTimeParseException");
        THROWN.put("uuid", "java/lang/IllegalArgumentException");
    }

    private TextParses() {
    }

    /** @return the kind of value the call parses its first argument, a text, as; or null for a call that parses none */
    public static String kindOf(final String owner, final String name, final String desc) {
        final boolean ofText = desc.startsWith("(Ljava/lang/String;") || desc.startsWith("(Ljava/lang/CharSequence;");
        return ofText ? KINDS.get(owner + "." + name) : null;
    }

    /** @return the type of the exception a parse of the kind throws where the text isn't one */
    public static String thrownBy(final String kind) {
        return THROWN.get(kind);
    }
}
