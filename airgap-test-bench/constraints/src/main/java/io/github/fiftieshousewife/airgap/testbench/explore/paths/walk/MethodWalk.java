package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms.simple;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.DeferredCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading.GraphReading;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// The walk of one method: its graph, its error sites' paths, its return and stores; its parts reach each other here
final class MethodWalk {

    static final Param THIS = new Param(0);

    final Walker g;
    final String owner;
    final MethodNode m;
    final int depth;
    final List<PathTo> paths = new ArrayList<>();
    final Map<String, Term> storedSoFar = new HashMap<>();
    final List<DeferredCall> deferred = new ArrayList<>();
    final TypedReads typed = new TypedReads(this);
    final Flow flow;
    final Reaching reaching;
    final Values values;
    final Built built;
    final CallValues calls;
    final Fields fields;
    final Substitution substitution;
    final Evaluation evaluation;
    final Contents contents;
    final Catching catching;
    final Sites sites;
    final Lifting lifting;
    final CallSites callSites;
    List<Term> superArgs = Collections.emptyList();
    String superDesc;

    MethodWalk(final Walker g, final Walked walked, final int depth) {
        this.g = g;
        this.owner = walked.owner;
        this.m = walked.method;
        this.depth = depth;
        this.flow = new Flow(m);
        this.reaching = new Reaching(this);
        this.values = new Values(this);
        this.built = new Built(this);
        this.calls = new CallValues(this);
        this.fields = new Fields(this);
        this.substitution = new Substitution(this);
        this.evaluation = new Evaluation(this);
        this.contents = new Contents(this);
        this.catching = new Catching(this);
        this.sites = new Sites(this);
        this.lifting = new Lifting(this);
        this.callSites = new CallSites(this);
    }

    void prepare() throws AnalyzerException {
        flow.analyse(owner, false);
    }

    MethodSummary run() throws AnalyzerException {
        flow.analyse(owner, true);
        flow.postDominators();
        contents.read();
        final MethodGraph read = graph(); // before the paths, whose caches change the values cut at a limit
        final Steps steps = new Steps(this).walked();
        contents.accumulators();
        typed.addSites();
        return MethodSummary.builder()
                .graph(read)
                .paths(paths)
                .returned(steps.returned())
                .returnsThis(steps.isThis())
                .stores(storedSoFar)
                .superArguments(superArgs)
                .superDescriptor(superDesc)
                .deferred(deferred)
                .build();
    }

    private MethodGraph graph() {
        return GraphReading.builder()
                .flow(flow)
                .side(reaching::cond)
                .never(evaluation::isNever)
                .stack(values::top)
                .actuals((i, mi) -> values.actuals(i, mi.desc, mi.getOpcode() == Opcodes.INVOKESTATIC))
                .targets(mi -> g.classes.names().contains(mi.owner)
                        ? g.dispatch.targetsOf(mi)
                        : Collections.emptyList())
                .line(values::line)
                .nullable(sites::mayBeAbsent)
                .failure(typed::failure)
                .saved(g.rowSaves::saved)
                .fieldOf((i, field) -> fields.resolve(field, values.top(i, 0)))
                .build()
                .read();
    }

    boolean isStatic() {
        return (m.access & Opcodes.ACC_STATIC) != 0;
    }

    String where(final int i) {
        return simple(owner) + "." + m.name + ":" + values.line(i);
    }

    MethodRef ref() {
        return new MethodRef(owner, m.name, m.desc);
    }

    // Lists the limit reached in this method, in the rules file, with what was lost there
    void reached(final String setting, final int value, final String lost) {
        g.summaries.bounds().reached(ref(), Limits.reached(setting, value, lost));
    }

    // A method's summary as this walk's call to it sees it, cut where the root's call graph cuts the call
    MethodSummary called(final MethodRef method) {
        return g.summaries.calledFrom(ref(), method, depth + 1);
    }

    // The instruction in full, which no other shares: where names its line, which several may share
    String place(final int i) {
        return owner + "." + m.name + m.desc + "@" + i;
    }

    // A method of a class, as the walk reads it
    @RequiredArgsConstructor
    static final class Walked {

        final String owner;
        final MethodNode method;
    }
}
