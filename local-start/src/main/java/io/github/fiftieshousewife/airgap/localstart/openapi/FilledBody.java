package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.Map;

// A body the explorer makes as a whole rather than from the document's schema: an object of the values given (see
// OpenBody), or one the settings give (see GivenBody)
interface FilledBody {

    Map<?, ?> filled(Map<String, String> values);
}
