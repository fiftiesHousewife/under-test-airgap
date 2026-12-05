package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * After a start that failed (a ready one needs none), builds answers for the requests its stand-in servers had none
 * for, from the types the application reads each answer into, and has the servers give them from the next start on.
 * Each type is built for once; the parsed requests are those the starts note (see {@link ParsedRequest#fileFor}). What
 * was built is written beside the profile, in {@code stand-ins/<system>.json}, for a person to review and copy into
 * {@link RecordedResponses#FOLDER}, never into the project by itself.
 */
@Builder
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The loop's own servers, which the round serves through")
public final class AnswerRound implements Round {

    private final StandInServers servers;
    private final AnswerBuilder answers;
    private final File parsed;
    private final File folder;
    private final Set<String> tried = new HashSet<>();

    @Override
    public List<String> build(final StartResult result) throws IOException, InterruptedException {
        return result.isReady() ? Collections.<String>emptyList() : build();
    }

    @Override
    public String saying() {
        return "built responses, from the types the application reads them into, for:";
    }

    /**
     * @return each request it built an answer for, as {@code system: METHOD path (type)}, or
     *     {@code (parser: type)} if the agent named the JSON library that reads it; empty if none was new
     * @throws IOException if the parsed requests can't be read, or the answers built can't be written
     * @throws InterruptedException if the build is stopped while answers are built
     */
    public List<String> build() throws IOException, InterruptedException {
        final Map<String, List<String[]>> wanted = servers.wanted(ParsedRequest.read(parsed));
        wanted.keySet().removeAll(tried);
        if (wanted.isEmpty()) {
            return Collections.emptyList();
        }
        tried.addAll(wanted.keySet());
        final List<String> built = new ArrayList<>();
        answers.build(wanted.keySet()).forEach((type, answer) -> {
            for (final String[] request : wanted.getOrDefault(type, Collections.<String[]>emptyList())) {
                servers.serve(request[0], request[1] + " " + request[2], answer);
                built.add(request[0] + ": " + request[1] + " " + request[2] + " (" + type.replace("\t", ": ") + ")");
            }
        });
        servers.writeBuilt(new File(folder, "stand-ins"));
        return built;
    }
}
