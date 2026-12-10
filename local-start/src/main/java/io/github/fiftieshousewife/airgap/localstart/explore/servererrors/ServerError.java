package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.FieldNames;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import java.util.Map;

/**
 * Why a request was answered with a server error (5xx), so the loop can say what to do about it: a statement the
 * stand-in refused or failed in the same request (its fault, named by the loop); a try varying one field, changing it
 * from its best value or sending an optional one (the application's own, not handling a value it was sent, shown if the
 * explorer made it up); or every field at its best (a row it needs may be missing, or a field needs a value the
 * explorer has no way to find).
 */
public final class ServerError {

    private ServerError() {
    }

    /**
     * @param page the response
     * @param changed the field a try changed from its best value; null if none
     * @param standIn whether a statement the stand-in refused or failed ran in the same request
     * @return why the page's status is a server error; null if it isn't one
     */
    public static String of(final Page page, final Map.Entry<String, String> changed, final boolean standIn) {
        return of(page.getStatus(), changed, standIn);
    }

    // Why, or null if the status isn't a server error
    static String of(final int status, final Map.Entry<String, String> changed, final boolean standIn) {
        if (status / 100 != 5) {
            return null;
        }
        if (standIn) {
            return "a statement the stand-in refused or failed in the same request, named above";
        }
        return changed == null ? "with every field at its best value: a row it needs may be missing, or a field needs"
                + " a value the explorer has no way to find; give one in the explore settings' values"
                : "only in the tries varying " + shown(changed) + ": the application doesn't handle it";
    }

    private static String shown(final Map.Entry<String, String> changed) {
        return FieldNames.isEdge(changed.getValue()) ? changed.getKey() + "=\"" + changed.getValue() + "\""
                : changed.getKey();
    }
}
