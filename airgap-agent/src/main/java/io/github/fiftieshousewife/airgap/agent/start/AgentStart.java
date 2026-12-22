package io.github.fiftieshousewife.airgap.agent.start;

import io.github.fiftieshousewife.airgap.agent.AirgapAgent;
import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.JsonLinesReport;
import io.github.fiftieshousewife.airgap.agent.RunFile;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import io.github.fiftieshousewife.airgap.agent.addresses.ProductionHost;
import io.github.fiftieshousewife.airgap.agent.comparisons.Comparisons;
import io.github.fiftieshousewife.airgap.agent.comparisons.Entered;
import io.github.fiftieshousewife.airgap.agent.files.ReadGate;
import io.github.fiftieshousewife.airgap.agent.jdbc.JdbcRedirects;
import io.github.fiftieshousewife.airgap.agent.jdbc.SqlRecord;
import io.github.fiftieshousewife.airgap.agent.jdbc.StandInServers;
import io.github.fiftieshousewife.airgap.agent.jvmsettings.JvmSettings;
import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import io.github.fiftieshousewife.airgap.agent.routes.RegisteredRoutes;
import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import io.github.fiftieshousewife.airgap.agent.spring.ParsedAnswers;
import io.github.fiftieshousewife.airgap.dialects.jdbc.TableData;
import java.io.UnsupportedEncodingException;
import java.lang.instrument.Instrumentation;

/**
 * Starts the agent, once {@link AirgapAgent} has put the jar on the bootstrap class path: reads the settings, has the
 * report summarised when the JVM ends, opens the gate, installs the hooks, and checks every hook is in place. Loaded
 * by the bootstrap class loader.
 */
public final class AgentStart {

    private AgentStart() {
    }

    /**
     * Starts the agent.
     *
     * @param arguments the agent's settings, as given on the command line
     * @param instrumentation the JVM's instrumentation
     * @throws UnsupportedEncodingException never: UTF-8 is always supported
     */
    public static void start(final String arguments, final Instrumentation instrumentation)
            throws UnsupportedEncodingException {
        final Settings settings = Settings.parse(arguments);
        ProductionHost.refuseToStartOnOne(settings.getProductionHosts());
        RunFile.write(settings);
        if (settings.getMode() == Mode.OFF) {
            return;
        }
        final JsonLinesReport report = new JsonLinesReport(settings.getReport(), settings.getProjectFolders().get(0));
        report.checkWritable();
        Runtime.getRuntime().addShutdownHook(new Thread(report::summarise, "airgap-summary"));
        ReadGate.open(settings);
        openRunFiles(settings);
        Gate.open(new Decider(settings, report));
        SelfCheck.run(Hooks.install(instrumentation, settings), settings.getWithoutHooks());
    }

    // The files beside the report that a test bench run or a test run reads and writes, each opened only in its runs
    private static void openRunFiles(final Settings settings) {
        ParsedAnswers.open(settings.getReport(), settings.getRun());
        RegisteredRoutes.open(settings.getReport(), settings.getRun());
        ServedRequests.open(settings.getReport(), settings.getRun());
        Comparisons.open(settings.getReport(), settings.getRun());
        Entered.open(settings.getReport(), settings.getRun());
        ServedRequests.whenEnded(Entered::ended);
        ServedRequests.whenEnded(Comparisons::ended);
        JvmSettings.open(settings.getReport(), settings.getRun());
        ServedRequests.whenEnded(JvmSettings::ended);
        JdbcRedirects.open(settings.getReport(), settings.getRun(), settings.getProjectFolders().get(0));
        StandInServers.open(settings.getReport(), settings.getRun());
        SqlRecord.open(settings);
        TableData.captureInto(TestBenchFiles.beside(settings.getReport(), settings.getRun(), "data"));
    }
}
