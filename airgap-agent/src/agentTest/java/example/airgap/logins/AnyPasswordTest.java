package example.airgap.logins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import example.airgap.JavaRuns;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// With the agent told passwords=any, Spring Security's DaoAuthenticationProvider signs in a user it holds with any
// password, so a password the local-start loop's explorer changed can't lock it out; a user it doesn't hold is still
// refused, and without the setting the password is checked as usual; the same for a subclass with its own check.
class AnyPasswordTest {

    private static final String ANY = ";run=local-start;passwords=any";

    private static int signIn(final Path folder, final String settings, final String... login)
            throws IOException, InterruptedException {
        return JavaRuns.exitCodeOf(LoginMain.class, "report=" + folder.resolve("calls.jsonl") + ";root=" + folder
                + settings, login);
    }

    @Test
    void signsInWithAnyPasswordOnlyWhenTold(@TempDir final Path folder) throws IOException, InterruptedException {
        assertAll(
                () -> assertThat(signIn(folder, ANY, "explorer", "changed")).isZero(),
                () -> assertThat(signIn(folder, ANY, "explorer", "changed", "own check")).isZero(),
                () -> assertThat(signIn(folder, ANY, "nobody", "changed")).isNotZero(),
                () -> assertThat(signIn(folder, ";run=local-start", "explorer", "changed")).isNotZero(),
                () -> assertThat(signIn(folder, ";run=local-start", "explorer", "changed", "own check")).isNotZero(),
                () -> assertThat(signIn(folder, ";run=local-start", "explorer", "secret", "own check")).isZero());
    }
}
