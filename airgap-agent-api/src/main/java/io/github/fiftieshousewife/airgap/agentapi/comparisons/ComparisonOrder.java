package io.github.fiftieshousewife.airgap.agentapi.comparisons;

/**
 * Numbers a method's comparisons in the order of its instructions, from 0: each call that compares two values (see
 * {@link CompareCalls}), each jump on one or two values but one on a comparing call's result, as the call is counted
 * for it, and each read of an item of an object array. The agent numbers the comparisons it keeps so as it rewrites
 * a method, and the explorer a method's gates so, so a comparison kept names its gate. It also keeps what the last
 * two instructions read: the name of a field, or of a method taking nothing and returning a value; a constant pushed
 * leaves them as they were. A step that is no comparison gives {@link #NOT_COMPARED}. Opcodes are the JVM's, as
 * numbers, as this code uses no bytecode library.
 */
public final class ComparisonOrder {

    public static final int NOT_COMPARED = -1;

    private static final int ACONST_NULL = 1;
    private static final int DCONST_1 = 15;
    private static final int AALOAD = 50;
    private static final int IFEQ = 153;
    private static final int IF_ICMPLE = 164;
    private static final int GETSTATIC = 178;
    private static final int GETFIELD = 180;
    private static final int CHECKCAST = 192;
    private static final int IFNULL = 198;
    private static final int IFNONNULL = 199;

    private int counted;
    private String last;
    private String before;
    private boolean booleanLast;
    private boolean comparedLast;

    /** @return the name one of the last two instructions read, the last first; null where neither read one */
    public String lastRead() {
        return last != null ? last : before;
    }

    /** @return whether the last instruction read a boolean by name */
    public boolean lastIsBoolean() {
        return booleanLast;
    }

    /** @return whether the last instruction was a comparing call, whose result a jump after it tests */
    public boolean lastIsCompared() {
        return comparedLast;
    }

    /**
     * @param owner the class the static method is on, in its internal form
     * @param name the method's name
     * @param descriptor the method's descriptor
     * @return the call's number among the method's comparisons, or {@link #NOT_COMPARED}
     */
    public int staticCall(final String owner, final String name, final String descriptor) {
        return called(CompareCalls.comparesStatic(owner, name), name, descriptor);
    }

    /**
     * @param name the method's name, for a call on an object
     * @param descriptor the method's descriptor
     * @return the call's number among the method's comparisons, or {@link #NOT_COMPARED}
     */
    public int call(final String name, final String descriptor) {
        return called(CompareCalls.compares(name, descriptor), name, descriptor);
    }

    /**
     * @param opcode a jump's opcode
     * @return its number among the method's comparisons, or {@link #NOT_COMPARED} for one that compares nothing, as
     *     a {@code GOTO}, or tests a comparing call's result
     */
    public int jump(final int opcode) {
        final boolean compares = isBetween(opcode, IFEQ, IF_ICMPLE) || isBetween(opcode, IFNULL, IFNONNULL);
        final int number = compares && !comparedLast ? counted++ : NOT_COMPARED;
        other();
        return number;
    }

    /**
     * @param opcode an instruction with no operand's opcode
     * @return its number among the method's comparisons for an object array's item read, else {@link #NOT_COMPARED}
     */
    public int instruction(final int opcode) {
        final int number = opcode == AALOAD ? counted++ : NOT_COMPARED;
        if (!isBetween(opcode, ACONST_NULL, DCONST_1)) {
            other();
        }
        return number;
    }

    /**
     * @param opcode a field instruction's opcode
     * @param name the field's name
     * @param descriptor the field's type descriptor
     */
    public void field(final int opcode, final String name, final String descriptor) {
        read(opcode == GETFIELD || opcode == GETSTATIC ? name : null, "Z".equals(descriptor));
    }

    /** @param opcode a type instruction's opcode: a cast leaves what was read as it was */
    public void type(final int opcode) {
        if (opcode != CHECKCAST) {
            other();
        }
    }

    /** Any other instruction that reads nothing by name, as a local variable's load or a dynamic call. */
    public void other() {
        read(null, false);
    }

    private int called(final boolean compares, final String name, final String descriptor) {
        final int number = compares ? counted++ : NOT_COMPARED;
        final boolean isGetter = descriptor.startsWith("()") && !descriptor.endsWith("V");
        read(isGetter ? name : null, descriptor.endsWith(")Z"));
        comparedLast = compares;
        return number;
    }

    private void read(final String name, final boolean isBoolean) {
        before = last;
        last = name;
        booleanLast = name != null && isBoolean;
        comparedLast = false;
    }

    private static boolean isBetween(final int opcode, final int first, final int lastOne) {
        return opcode >= first && opcode <= lastOne;
    }
}
