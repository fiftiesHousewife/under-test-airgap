package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.Map;

/**
 * A stubbed call's out parameters as the application reads them after the call, by index or by name: the answering
 * case's value for an out parameter, the value given back for an inout parameter it gives none, and for a function's
 * call, {@code {? = call f(?)}}, its status as the first; each as the getter's type (see OutValues), and whether the
 * last read was null.
 */
final class OutParameters {

    private final Stub stub;
    private final CallText call;
    private final Map<Object, Object> set;
    private boolean lastNull;

    // The values the application sets, as it sets them, by position or by name
    OutParameters(final Stub stub, final CallText call, final Map<Object, Object> set) {
        this.stub = stub;
        this.call = call;
        this.set = set;
    }

    // The parameter's value after the case answered
    Object get(final Object key, final Class<?> type, final StubCase answered) throws ReflectiveOperationException {
        final String text = textOf(key, answered);
        lastNull = text == null;
        return OutValues.as(text, type);
    }

    // The rows the case gives the parameter as its value, a cursor; null if it gives none
    Answer cursor(final Object key, final StubCase answered) {
        final String name = nameOf(key);
        return answered.getAnswers().stream().filter(answer -> name != null && name.equals(answer.getInto()))
                .findFirst().orElse(null);
    }

    boolean wasNull() {
        return lastNull;
    }

    private String nameOf(final Object key) {
        return key instanceof Integer ? call.nameAt((Integer) key, stub.getParameters())
                : CallText.plainName(String.valueOf(key));
    }

    private String textOf(final Object key, final StubCase answered) {
        if (Integer.valueOf(1).equals(key) && call.isReturning()) {
            return answered.getStatus();
        }
        final String name = nameOf(key);
        return answered.getOut().containsKey(name) ? answered.getOut().get(name)
                : call.values(stub.getParameters(), set).get(name);
    }
}
