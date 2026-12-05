package example.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Set;

// Calls the file gates as the hooks would from inside the JDK, on behalf of code outside the agent: the gates let the
// agent's own calls through undecided, so the gates' tests make theirs from here. The gates are named as text, so
// their tests can import this class without the two packages importing each other.
public final class CodeUnderTest {

    private static final String FILES = "io.github.fiftieshousewife.airgap.agent.files.";

    private CodeUnderTest() {
    }

    public static String copy(final Path source, final Path target) {
        return (String) call(gate("CopyGate", "copy", Path.class, Path.class), source, target);
    }

    public static String move(final Path source, final Path target) {
        return (String) call(gate("CopyGate", "move", Path.class, Path.class), source, target);
    }

    public static void link(final Path link, final Path target, final boolean symbolic) {
        call(gate("CopyGate", "link", Path.class, Path.class, boolean.class), link, target, symbolic);
    }

    public static boolean rename(final File file, final File destination) {
        return (Boolean) call(gate("CopyGate", "rename", File.class, File.class), file, destination);
    }

    public static String channel(final Path path, final Set<?> options) {
        return (String) call(gate("FileGate", "channel", Path.class, Set.class), path, options);
    }

    public static String open(final String name, final boolean append) {
        return (String) call(gate("FileGate", "open", String.class, boolean.class), name, append);
    }

    public static String randomAccess(final String name, final int mode) {
        return (String) call(gate("FileGate", "randomAccess", String.class, int.class), name, mode);
    }

    // The hook's exit: the write its start allowed has finished, and succeeded or not
    public static void finished(final String file, final boolean succeeded) {
        call(gate("WrittenFiles", "written", String.class, boolean.class), file, succeeded);
    }

    private static Method gate(final String gate, final String name, final Class<?>... parameters) {
        try {
            return Class.forName(FILES + gate).getMethod(name, parameters);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(gate + "." + name, e);
        }
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_RUNTIMEEXCEPTION",
            justification = "The gate's own exception is passed on unchanged, as a direct call would throw it")
    private static Object call(final Method method, final Object... arguments) {
        try {
            return method.invoke(null, arguments);
        } catch (InvocationTargetException e) {
            throw CodeUnderTest.<RuntimeException>unchecked(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(method.getName(), e);
        }
    }

    // Throws the gate's own exception as it is, checked or not, as a direct call would.
    @SuppressWarnings("unchecked")
    private static <T extends Throwable> T unchecked(final Throwable thrown) throws T {
        throw (T) thrown;
    }
}
