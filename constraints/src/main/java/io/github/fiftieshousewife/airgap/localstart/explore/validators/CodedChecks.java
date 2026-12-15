package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The constraints the checks a validator's code makes put on each field, read from its class file without loading
 * it, whatever the validator is built with: a builder whose checks it calls in a chain, Spring's Errors, or
 * preconditions that name no field, and the methods it passes its builder to. A check's meaning is the comparison on
 * the path to an error, such as a length greater than a bound, whatever the check is called; the field is named by the
 * setters on its chain, the text its error rejects it by, or the getter or read its value came from.
 */
public final class CodedChecks {

    private final ClassFiles classes;
    private final CheckMethods checks;

    /** @param files the class files of the application's class path */
    public CodedChecks(final ClassPathFiles files) {
        this.classes = new ClassFiles(files);
        this.checks = new CheckMethods(classes);
    }

    /**
     * @param className the validator's class, such as {@code org.example.LoanValidator}
     * @return each field its methods check, with what the checks hold; none if the class isn't on the class path
     */
    public Map<String, Declared> in(final String className) {
        return in(className, ignored -> true);
    }

    /**
     * @param className the validator's class, such as {@code org.example.LoanValidator}
     * @param methods whether to read a method of it, by its name, as the one an exception was thrown in: a validator
     *     often holds the checks of every request on its rows, each in a method of its own
     * @return each field those methods check, with what the checks hold; none if the class isn't on the class path
     */
    public Map<String, Declared> in(final String className, final Predicate<String> methods) {
        final Map<String, Declared> found = new LinkedHashMap<>();
        classes.named(className.replace('.', '/')).ifPresent(node -> node.methods.stream()
                .filter(method -> method.instructions.size() > 0 && methods.test(method.name)).forEach(method -> {
                    final ValidatorMethod read = new ValidatorMethod(checks, node.name, method);
                    merge(read, found);
                    read.passingBuilders().forEach(call -> checks.method(call)
                            .ifPresent(passed -> merge(new ValidatorMethod(checks, call.owner, passed), found)));
                }));
        return found;
    }

    private static void merge(final ValidatorMethod method, final Map<String, Declared> found) {
        method.read().forEach((name, declared) -> found.merge(name, declared, Declared::and));
    }
}
