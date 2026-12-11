package example.airgap.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.SuppressForbidden;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Run in a JVM of its own under the agent: connects to the stand-in for a Postgres at 192.0.2.1 and makes a table,
// then connects to the stand-in's H2 server, by the URL in the servers' file and by the database's own name, and
// prints, a line each, the rows each connection counted in the table or the error code it got.
@SuppressFBWarnings(value = {"DMI_CONSTANT_DB_PASSWORD", "DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD",
        "PATH_TRAVERSAL_IN"}, justification = "A test program: the stand-in's login, and the file the test names")
public final class StandInServing {

    private static final Pattern URL = Pattern.compile("\"url\":\"([^\"]*)\"");

    private StandInServing() {
    }

    @SuppressForbidden("A program the test starts; the test reads what it prints, a line for each connection")
    public static void main(final String... arguments) throws SQLException, IOException {
        try (Connection application = DriverManager.getConnection("jdbc:postgresql://192.0.2.1:5432/orders", "app",
                "tiger"); Statement statement = application.createStatement()) {
            statement.execute("create table served (id int)");
            final String url = urlIn(Paths.get(arguments[0]));
            System.out.println("by key\t" + counted(url));
            System.out.println("by name\t" + counted(url.substring(0, url.lastIndexOf('/') + 1) + "orders"));
        }
    }

    private static String counted(final String url) {
        try (Connection server = DriverManager.getConnection(url, "sa", "");
                Statement statement = server.createStatement();
                ResultSet rows = statement.executeQuery("select count(*) from served")) {
            rows.next();
            return "rows " + rows.getInt(1);
        } catch (SQLException failed) {
            return "error " + failed.getErrorCode();
        }
    }

    private static String urlIn(final Path servers) throws IOException {
        if (!Files.isRegularFile(servers)) {
            return "";
        }
        final Matcher url = URL.matcher(new String(Files.readAllBytes(servers), StandardCharsets.UTF_8));
        return url.find() ? url.group(1) : "";
    }
}
