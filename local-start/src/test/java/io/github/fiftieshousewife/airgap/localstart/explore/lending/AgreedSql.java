package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

// What the explorer reads from the SQL one request caused, read from one side's record as the explorer reads a try's:
// each lookup of a value the request sent, by table and column and whether a row held it, and the table its INSERT
// made a row in or reached. The record's lines before the request are read first, for the text of each statement
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A record the person running the test gives")
final class AgreedSql {

    private static final int DISTINCTIVE = 4;
    private static final Pattern QUOTES = Pattern.compile("^\"|\"$");
    private final GrowingFile record;
    private final TryReading reading = new TryReading(Collections.emptyList());

    // A side whose SQL isn't compared, as the application's record wasn't given: it reads nothing
    private AgreedSql(final File record) {
        this.record = record == null ? null : new GrowingFile(record);
    }

    // The mock's and the application's records, read only when the application's is given
    static List<AgreedSql> of(final File mock, final String application) {
        return application == null ? Arrays.asList(new AgreedSql(null), new AgreedSql(null))
                : Arrays.asList(new AgreedSql(mock), new AgreedSql(new File(application)));
    }

    // The fields a case is about, by name
    static Set<String> namesOf(final Collection<?> names) {
        final Set<String> about = new TreeSet<>();
        names.forEach(name -> about.add(String.valueOf(name)));
        return about;
    }

    // The distinctive values a case's change sets, as the request's JSON writes them and a statement binds them, a
    // whole number read as a Double without its .0: what it sends both sides alike, so each side's lookups of them
    // match. A shorter value, such as a code of 2, is left out, as unrelated statements bind it too
    static List<String> valuesOf(final Collection<?> values) {
        final List<String> strings = new ArrayList<>();
        values.stream().filter(Objects::nonNull).map(value -> QUOTES.matcher(JsonWriting.of(value)).replaceAll(""))
                .filter(text -> text.length() >= DISTINCTIVE).forEach(strings::add);
        return strings;
    }

    // A request to one side, giving what its response says
    interface Request {
        Set<String> said() throws IOException, InterruptedException;
    }

    // What the request's response says, with what the SQL it caused shows of the values it sent: the lines written
    // before it are read first, so the lines after are its own
    Set<String> during(final Request request, final Collection<String> sent)
            throws IOException, InterruptedException {
        if (record == null) {
            return request.said();
        }
        reading.readBefore(record.gained());
        final Set<String> said = new TreeSet<>(request.said());
        said.addAll(after(sent));
        return said;
    }

    private Set<String> after(final Collection<String> sent) throws IOException {
        final TryOutcome outcome = reading.of(TrySent.builder().text("").lines(record.gained()).build(), sent);
        final Set<String> read = new TreeSet<>();
        for (final Lookup lookup : outcome.getLookups()) {
            read.add(String.format(Locale.ROOT, "lookup %s.%s=%s %s", lower(lookup.getTable()),
                    lower(lookup.getColumn()), lookup.getValue(), lookup.isFound() ? "found" : "not found"));
        }
        tables(outcome, read);
        return read;
    }

    private static void tables(final TryOutcome outcome, final Set<String> read) {
        if (outcome.getMadeIn() != null) {
            read.add(String.format(Locale.ROOT, "made in %s", lower(outcome.getMadeIn())));
        }
        if (outcome.getReached() != null) {
            read.add(String.format(Locale.ROOT, "reached %s", lower(outcome.getReached())));
        }
    }

    private static String lower(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
