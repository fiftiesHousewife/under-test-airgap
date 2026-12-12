package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.Test;

// A date the first try sent as the run's date, which a failure is about, as one that must be in the future
class LaterDateTest {

    @Test
    void sendsADateASentenceIsAboutAWeekLaterWrittenAsBefore() {
        assertThat(tries(fields()).after(failed(400, "The parameter `submittedOnDate` must be in the future"))
                .getBody()).containsEntry("submittedOnDate", "18 December 2026");
    }

    @Test
    void sendsOnlyTheDateASentenceIsAboutLaterAndKeepsTheOthersItCompares() {
        final Map<String, Field> fields = fields(field("fromDate", "string", "01 April 2013"),
                field("toDate", "string", "01 April 2013"),
                field("repaymentsRescheduledTo", "string", "08 April 2013"));
        final Map<String, String> body = tries(fields).after(failed(403,
                "Repayments rescheduled date should be before from date or after to date.")).getBody();

        assertAll(
                () -> assertThat(body).containsEntry("repaymentsRescheduledTo", "18 December 2026"),
                () -> assertThat(body).containsEntry("fromDate", "11 December 2026").containsEntry("toDate",
                        "11 December 2026"));
    }

    @Test
    void keepsTheDateOfASentenceAboutAFieldNotSentThatItNeeds() {
        final CreateTries tries = tries(fields());
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        tries.after(failed(403, "Client with identifier 2 is not in Group with identifier 3"));
        tries.after(failed(400, "The parameter `submittedOnDate` is mandatory."));
        final Map<String, String> body = tries.after(failed(400, "The parameter `submittedOnDate` requires a"
                + " `dateFormat` parameter to be passed with it.")).getBody();

        assertAll(
                () -> assertThat(body).containsEntry("submittedOnDate", "11 December 2026"),
                () -> assertThat(body).containsEntry("dateFormat", "dd MMMM yyyy"));
    }

    @Test
    void sendsANestedDateSentAsThePlainRunDateAWeekLaterWhenItMustBeInTheFuture() {
        final CreateTries tries = tries(fields(field("periods.fromDate", "string", null),
                field("periods.dateFormat", "string", "dd MMMM yyyy")));
        tries.after(failed(400, "{\"errors\": [{\"parameterName\": \"fromDate\", \"defaultUserMessage\":"
                + " \"The parameter 'fromDate' is invalid\"}]}"));
        final Map<String, String> body = tries.after(failed(400, "{\"errors\": [{\"parameterName\": \"fromDate\","
                + " \"defaultUserMessage\": \"The parameter 'fromDate' must be in the future\"}]}")).getBody();

        assertThat(body).containsEntry("periods.fromDate", "2026-12-18");
    }
}
