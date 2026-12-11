package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;
import org.opentest4j.TestAbortedException;

// The generated ExpectedToFail, compiled and run on a test marked with it: a failure is counted aborted, with why, and
// a pass fails, saying to take the annotation off
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Compiling and loading the generated source throws what the compiler and reflection throw")
class ExpectedToFailTypeTest {

    private static final String PACKAGE = "org.example.behaviours";
    private static final String MARKED = "package " + PACKAGE + ";\npublic class Marked {\n"
            + "    @ExpectedToFail(\"the document marks parentId optional\")\n    public void test() {\n    }\n}\n";

    // The extension, and the marked test's method as JUnit gives it
    private static Compiled compiled(final Path folder) throws Exception {
        final File sources = folder.resolve(PACKAGE.replace('.', '/')).toFile();
        final JavaFile annotation = JavaFile.builder(PACKAGE, ExpectedToFailType.of(ClassName.get(PACKAGE,
                ExpectedToFailType.NAME))).build();
        final String written = write(new File(sources, "ExpectedToFail.java"), annotation.toString());
        final String marked = write(new File(sources, "Marked.java"), MARKED);
        ToolProvider.getSystemJavaCompiler().run(null, null, null, "-cp", System.getProperty("java.class.path"),
                "-d", folder.toString(), written, marked);
        final URLClassLoader loader = new URLClassLoader(new URL[] {folder.toUri().toURL()},
                ExpectedToFailTypeTest.class.getClassLoader());
        final Object extension = loader.loadClass(PACKAGE + ".ExpectedToFail$Extension").getConstructor()
                .newInstance();
        final Method test = loader.loadClass(PACKAGE + ".Marked").getMethod("test");
        return new Compiled((InvocationInterceptor) extension, (ReflectiveInvocationContext<?>) Proxy.newProxyInstance(
                loader, new Class<?>[] {ReflectiveInvocationContext.class},
                        (ignoredProxy, ignoredCalled, ignoredArguments) -> test));
    }

    private static String write(final File file, final String text) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return file.getPath();
    }

    @SuppressWarnings("unchecked")
    private static void run(final Compiled compiled, final InvocationInterceptor.Invocation<Void> test)
            throws Throwable {
        compiled.extension.interceptTestMethod(test, (ReflectiveInvocationContext<Method>) compiled.method, null);
    }

    // The generated extension, and the marked test's method as JUnit gives it
    private static final class Compiled {

        private final InvocationInterceptor extension;
        private final ReflectiveInvocationContext<?> method;

        Compiled(final InvocationInterceptor extension, final ReflectiveInvocationContext<?> method) {
            this.extension = extension;
            this.method = method;
        }
    }

    @Test
    void countsAFailureAbortedWithWhy(@TempDir final Path folder) throws Exception {
        final Compiled compiled = compiled(folder);
        assertThatThrownBy(() -> run(compiled, () -> {
            throw new AssertionError("expected 200 but was 400");
        })).isInstanceOf(TestAbortedException.class).hasMessage("Fails, as expected: the document marks parentId"
                + " optional").hasCauseInstanceOf(AssertionError.class);
    }

    @Test
    void failsAPassSayingToTakeTheAnnotationOff(@TempDir final Path folder) throws Exception {
        final Compiled compiled = compiled(folder);
        assertThatThrownBy(() -> run(compiled, () -> null)).isInstanceOf(AssertionError.class)
                .hasMessageStartingWith("Passes, so this fault is fixed: remove @ExpectedToFail.");
    }
}
