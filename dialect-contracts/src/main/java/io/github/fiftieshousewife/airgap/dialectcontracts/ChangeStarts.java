package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import liquibase.changelog.ChangeSet;
import liquibase.changelog.visitor.ChangeExecListener;

// Liquibase's listener, answering only the call that says a changeset starts: it tells the ledger, by the name
// Liquibase records the changeset under. A proxy, so as to answer one of the listener's many calls.
final class ChangeStarts implements InvocationHandler {

    private final Ledger ledger;

    private ChangeStarts(final Ledger ledger) {
        this.ledger = ledger;
    }

    static ChangeExecListener telling(final Ledger ledger) {
        return (ChangeExecListener) Proxy.newProxyInstance(ChangeStarts.class.getClassLoader(),
                new Class<?>[] {ChangeExecListener.class}, new ChangeStarts(ledger));
    }

    @Override
    @SuppressWarnings("PMD.ArrayAsParameterObject") // InvocationHandler fixes this signature
    public Object invoke(final Object proxy, final Method method, final Object[] arguments) {
        switch (method.getName()) {
            case "willRun":
                started(arguments[0]);
                return null;
            case "hashCode":
                return System.identityHashCode(proxy);
            case "equals":
                return proxy == arguments[0];
            case "toString":
                return "the ledger's changeset listener";
            default:
                return null;
        }
    }

    private void started(final Object what) {
        if (what instanceof ChangeSet) {
            final ChangeSet changeSet = (ChangeSet) what;
            ledger.starts(changeSet.getStoredFilePath() + "::" + changeSet.getId() + "::" + changeSet.getAuthor());
        }
    }
}
