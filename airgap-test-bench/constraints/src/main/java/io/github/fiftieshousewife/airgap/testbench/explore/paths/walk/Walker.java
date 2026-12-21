package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassFolders;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Dispatch;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.RequestConstants;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.RowSaves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SuperCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.ErrorMappers;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.ExceptionCodes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.StatusNumbers;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.Throwables;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/** The paths from a handler to each error site its request may reach, read from the application's classes. */
public final class Walker {

    static final int MOST_HELD = 32;
    static final int MAX_DEPTH = 16;
    static final int MOST_PATHS = 40_000;

    final ClassIndex classes;
    final ErrorMappers mappers;
    final Throwables throwables;
    final Dispatch dispatch;
    final ExceptionCodes exceptionCodes;
    final RowSaves rowSaves = new RowSaves(this::node);
    final Summaries summaries = new Summaries(this);
    private final RequestConstants requestConstants;
    private final Map<Term, Term> canonical = new HashMap<>();
    private final ConstantFields.Cache constantFields = new ConstantFields.Cache(this);

    /**
     * @param bytes each class file's bytes, by its path
     * @param classes the internal names of the application's classes, which are all the walk reads
     */
    public Walker(final Function<String, Optional<byte[]>> bytes, final Collection<String> classes) {
        this.classes = new ClassIndex(bytes, classes);
        this.mappers = new ErrorMappers(this.classes);
        this.throwables = new Throwables(this.classes.supers());
        this.requestConstants = new RequestConstants(this.classes);
        this.dispatch = new Dispatch(this.classes, requestConstants);
        this.exceptionCodes = new ExceptionCodes(this.classes, mappers, this::superCall);
    }

    /** @return a walker over the classes in the folders the text lists, separated by white space */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Reads the class folders the test bench names")
    public static Walker ofFolderList(final String text) throws IOException {
        return ofFolders(Arrays.stream(text.trim().split("\\s+"))
                .map(Paths::get)
                .collect(Collectors.toList()));
    }

    /** @return the walk over every class in the class folders, which are read in the order of the classes' names */
    public static Walker ofFolders(final List<Path> folders) throws IOException {
        final Map<String, Path> found = ClassFolders.found(folders);
        return new Walker(ClassFolders.bytes(found), new ArrayList<>(found.keySet()));
    }

    public boolean hasNoClasses() {
        return classes.names().isEmpty();
    }

    public int classesIndexed() {
        return classes.names().size();
    }

    public int methodsAnalysed() {
        return summaries.analysed();
    }

    /** @return each bound path reading reached since the handler's paths were asked for, by where, in order */
    public List<String> bounds() {
        return summaries.bounds().told();
    }

    /** @return the paths to each error site the handler reaches, each with the conditions it is taken under */
    public List<PathTo> paths(final String owner, final String name, final String desc) {
        summaries.clear();
        requestConstants.readFrom(owner, name, desc);
        return summary(new MethodRef(owner, name, desc), 0).getPaths();
    }

    /** @return the class as read, or null if it isn't among the classes walked */
    public ClassNode node(final String owner) {
        return classes.node(owner);
    }

    /** @return the method the class declares, or null if it declares none by that name and descriptor */
    public MethodNode method(final String owner, final String name, final String desc) {
        return classes.method(owner, name, desc);
    }

    /** Reads the constants a handler's request loads, which choose among the many classes a call may run. */
    public void handling(final MethodRef handler) {
        requestConstants.readFrom(handler.getOwner(), handler.getName(), handler.getDesc());
    }

    public List<MethodRef> targets(final String owner, final String name, final String desc) {
        return dispatch.targets(owner, name, desc);
    }

    /** @return what the method returns, stores and fails with, by its parameters, its calls cut by its call graph */
    public MethodSummary summary(final MethodRef method, final int depth) {
        return summaries.ofRoot(method, depth);
    }

    boolean clientError(final Site site) {
        final String type = site.getThrown();
        return type == null || mappers.isClientError(type);
    }

    /** @return the status the site ends a request with: its exception's mapper's, and 400 for an error-list site */
    public int statusOf(final Site site) {
        final String type = site.exception();
        return type == null ? StatusNumbers.BAD_REQUEST : mappers.statusOf(type);
    }

    Term constantField(final String owner, final String constant, final String field) {
        return constantFields.of(owner, constant, field);
    }

    Term canon(final Term e) {
        return e == null ? null : canonical.computeIfAbsent(e, k -> k);
    }

    private SuperCall superCall(final String type, final String desc) {
        final MethodSummary s = summary(new MethodRef(type, "<init>", desc), 1);
        return new SuperCall(s.getSuperArguments(), s.getSuperDescriptor());
    }
}
