package io.github.fiftieshousewife.airgap.gradle;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.tasks.JavaExec;

// The command a JavaExec task runs, put together from its parts, since getCommandLine() on newer Gradle gives only
// [null] for a task whose java comes from a toolchain: the java program (its executable, or from Gradle 6.7 its
// toolchain's launcher), every JVM argument (the agent's among them), the class path, the main class (getMainClass()
// from Gradle 6.4, getMain() before it) and the program's arguments. The newer methods are read by reflection, since
// the plugin is compiled against Gradle 5.6's API.
final class JavaProgram {

    private JavaProgram() {
    }

    static List<String> commandOf(final JavaExec task) {
        final List<String> command = new ArrayList<>();
        command.add(of(task));
        command.addAll(task.getAllJvmArgs());
        command.add("-cp");
        command.add(task.getClasspath().getAsPath());
        command.add(mainClass(task));
        command.addAll(task.getArgs());
        task.getArgumentProviders().forEach(provider -> provider.asArguments().forEach(command::add));
        return command;
    }

    private static String mainClass(final JavaExec task) {
        try {
            return String.valueOf(call(call(task, "getMainClass"), "get"));
        } catch (ReflectiveOperationException beforeGradle64) {
            try {
                return String.valueOf(call(task, "getMain"));
            } catch (ReflectiveOperationException none) {
                throw new IllegalStateException("airgap: can't tell the start task's main class", none);
            }
        }
    }

    private static String of(final JavaExec task) {
        if (task.getExecutable() != null) {
            return task.getExecutable();
        }
        try {
            final Object launcher = call(call(task, "getJavaLauncher"), "get");
            final Object path = launcher == null ? null : call(call(launcher, "getExecutablePath"), "getAsFile");
            if (path instanceof File) {
                return ((File) path).getAbsolutePath();
            }
        } catch (ReflectiveOperationException beforeGradle67) {
            // No toolchain launcher: the java Gradle itself runs on, as Gradle would use.
            return gradlesJava();
        }
        return gradlesJava();
    }

    private static String gradlesJava() {
        return new File(System.getProperty("java.home"), "bin" + File.separator + "java").getAbsolutePath();
    }

    private static Object call(final Object target, final String method) throws ReflectiveOperationException {
        try {
            return target == null ? null : target.getClass().getMethod(method).invoke(target);
        } catch (InvocationTargetException failed) {
            throw new ReflectiveOperationException(failed.getCause());
        }
    }
}
