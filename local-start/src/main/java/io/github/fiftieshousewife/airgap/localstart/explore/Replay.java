package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.dates.RelativeDates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Sends the behaviours a person approved again, in the order they were sent, each with the values it had and those
// the explore settings give, keeps what each answered and the SQL it sent for the first time, and writes them as the
// explorer writes its own, so a person can approve them in turn. In the same order on a new start, a statement is
// first sent by the same request as before, so a request that now sends other SQL, or none, shows. A form's hidden
// value an earlier answer gave, such as a token against forged requests, is sent as approved, not as this start's
// answer gave it. A date kept relative to today is sent as the date that far from the day it is replayed.
final class Replay {

    private final ExploreSettings settings;
    private final Statements statements;
    private final File behaviours;
    private RelativeDates dates = new RelativeDates(Clock.systemDefaultZone());
    private final Map<String, Operation> operations = new HashMap<>();

    Replay(final ExploreSettings settings, final File record, final File behaviours) {
        this.settings = settings;
        this.statements = new Statements(record);
        this.behaviours = behaviours;
    }

    // Reads each date the behaviours keep relative to today as the date that far from today
    Replay relativeTo(final RelativeDates today) {
        this.dates = today;
        return this;
    }

    // The operations the application's API document describes, so a behaviour that called one is sent as it says
    Replay describedBy(final List<Operation> described) {
        described.forEach(operation -> operations.put(operation.key(), operation));
        return this;
    }

    void run(final Browser browser, final File approved, final ExploreLog out) throws IOException {
        final List<Behaviour> was = Behaviours.read(approved);
        out.limitedTo(was.size());
        statements.gained();
        statements.meetingData();
        final List<Behaviour> now = new ArrayList<>();
        for (final Behaviour each : was) {
            final Operation operation = operations.get(each.getMethod() + " " + each.getAddress());
            final Route route = operation != null ? Requests.of(operation, settings.getValues().keySet())
                    : Route.mapped(each.getMethod(), Urls.resolve(settings.getBase(), each.getAddress()));
            final Map<String, String> values = dates.read(each.valuesWith(settings.getValues()));
            now.add(each.answered(browser.answer(route, values), statements.gained(), statements.used()));
        }
        Behaviours.write(behaviours, now, dates);
        out.compared(was, now);
    }
}
