package io.github.fiftieshousewife.airgap.agent.start;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.hooks.Hook;
import io.github.fiftieshousewife.airgap.agent.hooks.HookMethods;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.lang.instrument.Instrumentation;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.dynamic.Nexus;

// Installs the hooks: rewrites the JDK's classes, those already loaded and those loaded later, so each risky method
// calls Gate before it does anything else. Any class that can't be rewritten is kept, with why, for the
// self-check's message.
final class Hooks {

    private static final Pattern LINE_BREAK = Pattern.compile("\\R");

    private Hooks() {
    }

    static List<String> install(final Instrumentation instrumentation, final Settings settings)
            throws UnsupportedEncodingException {
        final Set<String> without = settings.getWithoutHooks();
        final ByteArrayOutputStream errorText = new ByteArrayOutputStream();
        // The advice classes are loaded from the bootstrap class path, which Byte Buddy can't read class files from;
        // the agent's jar is also on the system class path, so their class files are read from there.
        final ClassFileLocator adviceFiles = ClassFileLocator.ForClassLoader.ofSystemLoader();
        final AgentBuilder builder = withJdkHooks(builder(instrumentation, errorText), without, adviceFiles);
        loadHookedClasses();
        final AgentBuilder application = ApplicationHooks.addTo(builder, adviceFiles);
        // Spring Security's password check is hooked only when any password is accepted, so its advice always skips it
        (settings.acceptsAnyPassword() ? LoginHooks.addTo(application, adviceFiles) : application)
                .installOn(instrumentation);
        return errorLines(new String(errorText.toByteArray(), StandardCharsets.UTF_8));
    }

    private static AgentBuilder builder(final Instrumentation instrumentation, final ByteArrayOutputStream errorText)
            throws UnsupportedEncodingException {
        // Byte Buddy's nexus, which the hooks never use, reaches for sun.misc.Unsafe when a builder is made, and JDK 24
        // and later print a warning about it. The property's name is shaded, so it turns off only the agent's own copy.
        System.setProperty(Nexus.PROPERTY, Boolean.TRUE.toString());
        return new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(new TypeCaches())
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.StreamWriting(new PrintStream(errorText, true, "UTF-8"))
                        .withErrorsOnly())
                .ignore(nameStartsWith("io.github.fiftieshousewife.airgap."))
                .assureReadEdgeTo(instrumentation, Gate.class);
    }

    private static AgentBuilder withJdkHooks(final AgentBuilder start, final Set<String> without,
            final ClassFileLocator adviceFiles) {
        AgentBuilder builder = start;
        for (final Hook hook : Hook.values()) {
            if (!without.contains(hook.id()) && hook.appliesHere()) {
                final Advice advice = Advice.to(hook.getAdvice(), adviceFiles);
                builder = builder.type(named(hook.getTypeName()))
                        .transform((type, ignoredDescription, ignoredLoader, ignoredModule, ignoredDomain) ->
                                type.visit(advice.on(hook.getMethods())));
            }
        }
        return builder;
    }

    private static List<String> errorLines(final String text) {
        final List<String> lines = new ArrayList<>();
        for (final String line : LINE_BREAK.split(text)) {
            if (line.startsWith("[Byte Buddy] ERROR")) {
                lines.add(line);
            }
        }
        return lines;
    }

    // Loads every class the hooks rewrite before installing them, so each is rewritten once it's loaded rather than
    // while it loads; rewriting while loading can make Byte Buddy need the class it's in the middle of loading.
    private static void loadHookedClasses() {
        for (final Hook hook : Hook.values()) {
            // A class this JDK lacks is reported by the self-check, as a hook missing.
            HookMethods.load(hook.getTypeName());
        }
    }
}
