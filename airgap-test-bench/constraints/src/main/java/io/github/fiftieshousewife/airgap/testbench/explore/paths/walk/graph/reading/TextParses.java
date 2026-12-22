package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import java.util.HashMap;
import java.util.Map;

/** The methods that parse a text as a value, each failing with an exception where the text isn't one. */
public final class TextParses {

    private static final String NUMBER = "number";
    private static final String NOT_A_NUMBER = "java/lang/NumberFormatException";
    private static final Map<String, String> KINDS = new HashMap<>();
    private static final Map<String, String> THROWN = new HashMap<>();

    static {
        for (final String boxed : new String[] {"Long", "Integer", "Double", "Short", "Float"}) {
            add("java/lang/" + boxed + ".valueOf", NUMBER, NOT_A_NUMBER);
            add("java/lang/" + boxed + ".parse" + ("Integer".equals(boxed) ? "Int" : boxed), NUMBER, NOT_A_NUMBER);
        }
        add("java/math/BigDecimal.<init>", NUMBER, NOT_A_NUMBER);
        add("java/math/BigInteger.<init>", NUMBER, NOT_A_NUMBER);
        add("java/text/NumberFormat.parse", NUMBER, "java/text/ParseException");
        add("java/text/DecimalFormat.parse", NUMBER, "java/text/ParseException");
        for (final String time : new String[] {"LocalDate", "LocalDateTime", "LocalTime"}) {
            add("java/time/" + time + ".parse", "date", "java/time/format/DateTimeParseException");
        }
        add("java/util/UUID.fromString", "uuid", "java/lang/IllegalArgumentException");
    }

    private TextParses() {
    }

    private static void add(final String call, final String kind, final String thrown) {
        KINDS.put(call, kind);
        THROWN.put(call, thrown);
    }

    /** @return the kind of value the call parses its first argument, a text, as; or null for a call that parses none */
    public static String kindOf(final String owner, final String name, final String desc) {
        final boolean ofText = desc.startsWith("(Ljava/lang/String;") || desc.startsWith("(Ljava/lang/CharSequence;");
        return ofText ? KINDS.get(owner + "." + name) : null;
    }

    /** @return the type of the exception the call throws where its text isn't of the kind it parses */
    public static String thrownBy(final String owner, final String name) {
        return THROWN.get(owner + "." + name);
    }
}
