package io.github.fiftieshousewife.airgap.dialects;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What no statement given to a stand-in by a project's rules, a schema file or the statement check may hold: H2's ways
 * to run code, read or write files, reach a URL or a directory of names, or start a script. The statement check runs
 * H2 without the agent, so this is its only guard; in a start H2 runs under the agent, which refuses such calls
 * anyway. A function may be made of a class's method ({@code CREATE ALIAS ... FOR 'class.method'}), but not of the
 * JDK's ways to start programs, load code, or reach files and the network. A function written as Java source
 * ({@code CREATE ALIAS ... AS}) is refused in a schema file and in a statement checked, where nobody wrote it as a
 * rule, but not in a project's pack, which the project writes with a case that proves it.
 */
public final class Refusals {

    private static final Pattern ROUTES = Pattern.compile("(?i)\\b(?:RUNSCRIPT|CREATE\\s+(?:FORCE\\s+)?(?:LOCAL\\s+"
            + "TEMPORARY\\s+|GLOBAL\\s+TEMPORARY\\s+)?LINKED\\s+TABLE|LINK_SCHEMA|CREATE\\s+(?:FORCE\\s+)?AGGREGATE|"
            + "JAVA_OBJECT_SERIALIZER|FILE_READ|FILE_WRITE|CSVREAD|CSVWRITE|BACKUP\\s+TO|SCRIPT\\b[^;]*\\bTO|INIT\\s*="
            + "|ENGINE\\s+['\"]|javax?\\.naming|ldap:|rmi:)");
    private static final Pattern TRIGGER_SOURCE = Pattern.compile(
            "(?i)\\bCREATE\\s+(?:FORCE\\s+)?TRIGGER\\b.*\\bAS\\s");
    private static final Pattern ALIAS_SOURCE = Pattern.compile("(?i)\\bCREATE\\s+(?:FORCE\\s+)?ALIAS\\s+"
            + "(?:IF\\s+NOT\\s+EXISTS\\s+)?[\\w.\"]+\\s+(?:DETERMINISTIC\\s+)?AS\\b");
    private static final Pattern ALIAS_TARGET = Pattern.compile(
            "(?i)\\bCREATE\\s+(?:FORCE\\s+)?ALIAS\\b[^;]*?\\bFOR\\s+'([^']+)'");
    private static final Pattern UNSAFE_TARGETS = Pattern.compile("^(?:java\\.lang\\.(?:Runtime|ProcessBuilder|System"
            + "|ClassLoader|Thread|reflect\\.|invoke\\.)|java\\.(?:io|nio\\.file|net|rmi)\\.|javax?\\.naming\\.|"
            + "javax\\.script\\.|sun\\.|jdk\\.|org\\.h2\\.)");

    private Refusals() {
    }

    /**
     * @param sql a statement from a project's pack: a function written as Java source is allowed
     * @return why it is refused, or null if it isn't
     */
    public static String inAPack(final String sql) {
        final Matcher target = ALIAS_TARGET.matcher(sql);
        if (target.find() && UNSAFE_TARGETS.matcher(target.group(1)).find()) {
            return "a function made of " + target.group(1) + ", which starts programs, loads code, or reaches files"
                    + " or the network";
        }
        return ROUTES.matcher(sql).find() || TRIGGER_SOURCE.matcher(sql).find()
                ? "a statement that runs code, reads or writes files, or reaches a URL" : null;
    }

    /**
     * @param sql a statement from a schema file, a rule's rewrite, or the statement check
     * @return why it is refused, or null if it isn't
     */
    public static String anywhere(final String sql) {
        return ALIAS_SOURCE.matcher(sql).find() ? "a function written as Java source" : inAPack(sql);
    }
}
