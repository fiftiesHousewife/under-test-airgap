package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms.simple;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.BodyPresence;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Pruning;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Receivers;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// Each call in a method: an error made by a factory or a constructor is a site, a call of the superclass's constructor
// is kept, a call of a parameter is deferred to the caller, and a call into the application is followed
final class CallSites {

    private final MethodWalk w;

    CallSites(final MethodWalk w) {
        this.w = w;
    }

    void call(final int i, final MethodInsnNode mi) {
        nullUse(i, mi);
        rowSaved(i, mi);
        if (isSite(i, mi) || mi.getOpcode() == Opcodes.INVOKEINTERFACE && w.lifting.functional(i, mi)) {
            return;
        }
        if (w.g.classes.names().contains(mi.owner)) {
            intoApplication(i, mi);
        }
    }

    // What a call returns: what the method returns, in the caller's terms, where it reads the body or the receiver, is
    // a parameter, or is computed from its parameters by calls outside the application; else the call itself
    Term returnedBy(final Invocation c) {
        final MethodSummary s = onlyTarget(c.call);
        return s != null && !s.isReturnsThis() && Receivers.worthLifting(s.getReturned(), w.g.classes.names()::contains)
                ? lifted(s.getReturned(), c)
                : c.asCall();
    }

    private Term lifted(final Term returned, final Invocation c) {
        final Term out = w.substitution.subst(returned, w.values.actuals(c.at, c.call.desc, c.receiver == null));
        return Pruning.liftedOrCall(returned, out, c.asCall());
    }

    private void intoApplication(final int i, final MethodInsnNode mi) {
        final Map<Integer, Term> actual = w.values.actuals(i, mi.desc, mi.getOpcode() == Opcodes.INVOKESTATIC);
        w.g.dispatch.targetsOf(mi)
                .forEach(t -> w.lifting.lift(w.sites.checked(w.called(t), i, actual), actual,
                        () -> w.reaching.reach(i)));
    }

    // A call on a body's value that may be absent is a site where the value is null, as the call then throws; none
    // where every way to it checked the value is present. After it, the value is present
    private void nullUse(final int i, final MethodInsnNode mi) {
        final Term recv = receiverOf(i, mi);
        if (recv == null || !w.sites.mayBeAbsent(recv)) {
            return;
        }
        final String path = BodyPresence.keyOf(recv);
        if (!w.sites.present.isPresent(path, i)) {
            w.sites.addSite(i, w.sites.at(i).kind(Site.NULL_USE).code(new Const(Site.NULL_POINTER))
                    .arguments(Collections.singletonList(recv)), new Condition("==", recv, new Const(null)));
        }
        w.sites.present.presentAfter(i, path);
    }

    // A row a repository saves is a site whose arguments are its columns and values, followed to the handler as any
    private void rowSaved(final int i, final MethodInsnNode mi) {
        final EntityColumns columns = w.g.rowSaves.saved(mi.owner, mi.name);
        if (columns != null) {
            w.sites.addSite(i, w.sites.at(i).kind(Site.ROW_SAVED).code(new Const(columns.getEntity()))
                    .arguments(columns.values(field -> w.fields.resolve(field, w.values.top(i, 0)))));
        }
    }

    private Term receiverOf(final int i, final MethodInsnNode mi) {
        final boolean none = mi.getOpcode() == Opcodes.INVOKESTATIC || "<init>".equals(mi.name);
        return none ? null : w.values.top(i, Type.getArgumentTypes(mi.desc).length);
    }

    // The summary of the one application method the call runs, other than a constructor, or null
    private MethodSummary onlyTarget(final MethodInsnNode mi) {
        final boolean ours = w.g.classes.names().contains(mi.owner) && !"<init>".equals(mi.name);
        final List<MethodRef> ts = ours ? w.g.dispatch.targetsOf(mi) : Collections.<MethodRef>emptyList();
        return ts.size() == 1 ? w.called(ts.get(0)) : null;
    }

    private boolean isSite(final int i, final MethodInsnNode mi) {
        return isErrorFactory(mi) ? factorySite(i, mi) : "<init>".equals(mi.name) && constructor(i, mi);
    }

    private boolean isErrorFactory(final MethodInsnNode mi) {
        final Type ret = Type.getReturnType(mi.desc);
        return ret.getSort() == Type.OBJECT && w.g.mappers.errorTypes().contains(ret.getInternalName())
                && mi.getOpcode() == Opcodes.INVOKESTATIC;
    }

    private boolean factorySite(final int i, final MethodInsnNode mi) {
        final List<Term> as = w.values.args(i, mi.desc);
        final String kind = simple(Type.getReturnType(mi.desc).getInternalName()) + "." + mi.name;
        final Term code = as.isEmpty() ? new Unknown("code") : as.get(0);
        w.sites.addSite(i, w.sites.at(i).kind(kind).code(code).arguments(as));
        return true;
    }

    private boolean constructor(final int i, final MethodInsnNode mi) {
        final Term recv = w.values.top(i, Type.getArgumentTypes(mi.desc).length);
        if (isSuperCall(recv, mi)) {
            w.superArgs = w.values.args(i, mi.desc);
            w.superDesc = mi.desc;
            return true;
        }
        return Constants.madeBy(recv) != null && (w.catching.caughtHere(i, mi.owner) || thrownSite(i, mi));
    }

    boolean isSuperCall(final Term recv, final MethodInsnNode mi) {
        return recv.equals(MethodWalk.THIS) && "<init>".equals(w.m.name)
                && mi.owner.equals(w.g.classes.superOf(w.owner));
    }

    private boolean thrownSite(final int i, final MethodInsnNode mi) {
        final boolean declared = w.g.mappers.errorTypes().contains(mi.owner);
        if (!w.g.types.isThrowable(mi.owner) && !declared) {
            return false;
        }
        final Term code = declared
                ? w.values.args(i, mi.desc).stream().findFirst().orElse(new Unknown("code"))
                : w.g.exceptionCodes.of(mi.owner, mi.desc, w.values.actuals(i, mi.desc, false));
        w.sites.addSite(i, w.sites.at(i)
                .kind("new " + simple(mi.owner))
                .code(code)
                .arguments(w.values.args(i, mi.desc))
                .thrown(declared ? null : mi.owner));
        return true;
    }
}
