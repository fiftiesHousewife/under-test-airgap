package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Callers;
import io.github.fiftieshousewife.airgap.agent.text.Prefixes;
import java.util.Arrays;
import java.util.List;

/**
 * Who sent a statement, from the stack: the library it went through ({@code hibernate}, {@code spring-jdbc},
 * {@code mybatis}, {@code liquibase} and the like, or {@code jdbc} for none), the nearest to the driver; and the
 * project's code that sent it, the first frame of the project's packages where they are given, otherwise the first
 * that belongs to no JDK, test runner, driver, pool or data library.
 */
public final class SqlFrames {

    private static final String[][] LIBRARIES = {
        {"org.hibernate.", "hibernate"}, {"org.eclipse.persistence.", "eclipselink"},
        {"org.springframework.batch.", "spring-batch"}, {"org.springframework.jdbc.", "spring-jdbc"},
        {"org.apache.ibatis.", "mybatis"}, {"org.mybatis.", "mybatis"}, {"org.jooq.", "jooq"},
        {"liquibase.", "liquibase"}, {"org.flywaydb.", "flyway"}, {"org.quartz.", "quartz"},
    };
    private static final List<String> NOT_THE_PROJECT = Arrays.asList("java.", "javax.", "jdk.", "sun.", "com.sun.",
            "io.github.fiftieshousewife.airgap.", "org.junit.", "junit.", "org.gradle.", "worker.org.gradle.",
            "org.apache.maven.surefire.", "net.bytebuddy.", "org.springframework.", "org.hibernate.",
            "org.eclipse.persistence.", "org.apache.ibatis.", "org.mybatis.", "org.jooq.", "liquibase.",
            "org.flywaydb.", "org.quartz.", "com.zaxxer.", "org.apache.commons.dbcp", "com.mchange.",
            "org.apache.tomcat.jdbc.",
            "org.postgresql.", "org.h2.", "oracle.jdbc.", "com.mysql.", "org.mariadb.", "com.microsoft.sqlserver.",
            "org.hsqldb.", "org.apache.derby.", "org.sqlite.", "com.ibm.db2.", "net.sourceforge.jtds.");

    private static final String UNKNOWN = "(unknown)";
    private static final List<String> RECORDING = Arrays.asList(SqlFile.class.getName(), SqlRecord.class.getName(),
            SqlFrames.class.getName());

    private SqlFrames() {
    }

    // The recording's own frames, never the code that sent a statement, whatever the project's packages are
    private static boolean isRecording(final StackTraceElement frame) {
        return RECORDING.contains(frame.getClassName())
                || frame.getClassName().startsWith("io.github.fiftieshousewife.airgap.agent.advice.");
    }

    /**
     * @param frames the stack, innermost first
     * @return the library nearest the driver that the statement went through, or {@code jdbc} for none
     */
    public static String via(final StackTraceElement... frames) {
        for (final StackTraceElement frame : frames) {
            final String library = library(frame.getClassName());
            if (library != null) {
                return library;
            }
        }
        return "jdbc";
    }

    private static String library(final String className) {
        for (final String[] library : LIBRARIES) {
            if (className.startsWith(library[0])) {
                return library[1];
            }
        }
        return null;
    }

    /**
     * @param project the project's package prefixes, or none
     * @param frames the stack, innermost first
     * @return the frame that sent the statement, as {@code class.method(File.java:line)}, or {@code (unknown)}
     */
    public static String caller(final List<String> project, final StackTraceElement... frames) {
        if (!project.isEmpty()) {
            return new Callers(project).caller(Arrays.stream(frames).filter(frame -> !isRecording(frame))
                    .toArray(StackTraceElement[]::new));
        }
        for (final StackTraceElement frame : frames) {
            if (!Prefixes.startsWithAny(frame.getClassName(), NOT_THE_PROJECT)) {
                return frame.toString();
            }
        }
        return UNKNOWN;
    }
}
