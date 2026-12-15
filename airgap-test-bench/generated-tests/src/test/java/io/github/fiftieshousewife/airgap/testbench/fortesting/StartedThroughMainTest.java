package io.github.fiftieshousewife.airgap.testbench.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// The class the test bench generates for an application's tests, compiled with the files written beside it and started
// on each of Spring Boot's oldest and newest major versions, as a component's tests start it: the context it returns
// must be the one the application's main method built
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own folder and the jars the build names")
class StartedThroughMainTest {

    private static final String MAIN = "org.example.shop.ShopApplication";
    private static final int SPRING_BOOT_4_NEEDS = 17;

    @ParameterizedTest
    @ValueSource(strings = {"2", "4"})
    void startsTheApplicationThroughItsMainMethodAndReturnsTheContextItBuilt(final String springBoot,
            @TempDir final Path folder) throws IOException, ReflectiveOperationException {
        assumeTrue(!"4".equals(springBoot) || javaVersion() >= SPRING_BOOT_4_NEEDS, "Spring Boot 4 needs Java 17");
        final List<File> jars = jars(springBoot);
        final File classes = compiled(folder, jars);
        Files.write(new File(classes, ForTestingSource.STAND_INS).toPath(), new byte[0]);
        write(new File(classes, StartedType.FACTORIES), StartedType.naming("org.example.shop"));
        assertThat(greetingFromTheStartedContext(classes, jars)).isEqualTo("hello");
    }

    private static Object greetingFromTheStartedContext(final File classes, final List<File> jars)
            throws IOException, ReflectiveOperationException {
        final Thread thread = Thread.currentThread();
        final ClassLoader before = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(classPath(classes, jars), null)) {
            thread.setContextClassLoader(loader);
            final Object context = loader.loadClass(MAIN + ForTestingSource.SUFFIX)
                    .getMethod("start", String[].class).invoke(null, (Object) new String[0]);
            final Method getBean = context.getClass().getMethod("getBean", String.class);
            final Object greeting = getBean.invoke(context, "greeting");
            context.getClass().getMethod("close").invoke(context);
            return greeting;
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    static URL[] classPath(final File classes, final List<File> jars) throws IOException {
        final List<URL> urls = new ArrayList<>();
        urls.add(classes.toURI().toURL());
        for (final File jar : jars) {
            urls.add(jar.toURI().toURL());
        }
        return urls.toArray(new URL[0]);
    }

    // The sample application and the generated class, compiled against Spring Boot's jars
    static File compiled(final Path folder, final List<File> jars) throws IOException {
        final File sources = folder.resolve("src").toFile();
        final File classes = folder.resolve("classes").toFile();
        final List<String> arguments = new ArrayList<>(List.of("-d", classes.getPath(), "-classpath",
                jars.stream().map(File::getPath).reduce((one, other) -> one + File.pathSeparator + other)
                        .orElse("")));
        for (final Map.Entry<String, String> source
                : ForTestingSource.files(MAIN, Collections.emptyList(), List.of()).entrySet()) {
            arguments.add(write(new File(sources, source.getKey()), source.getValue()).getPath());
        }
        arguments.add(write(new File(sources, "org/example/shop/ShopApplication.java"), sample()).getPath());
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler.run(null, null, null, arguments.toArray(new String[0]))).as("compiled").isZero();
        return classes;
    }

    static List<File> jars(final String springBoot) {
        final String path = System.getProperty("airgap.springBoot" + springBoot);
        assumeTrue(path != null, "the build names Spring Boot " + springBoot + "'s jars");
        final List<File> jars = new ArrayList<>();
        for (final String each : path.split(File.pathSeparator)) {
            jars.add(new File(each));
        }
        return jars;
    }

    private static String sample() throws IOException {
        try (InputStream in = StartedThroughMainTest.class.getResourceAsStream("started/ShopApplication.java")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static File write(final File file, final String text) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static int javaVersion() {
        final String version = System.getProperty("java.specification.version");
        return Integer.parseInt(version.startsWith("1.") ? version.substring(2) : version);
    }
}
