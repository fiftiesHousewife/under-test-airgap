package io.github.fiftieshousewife.airgap.agent.settings;

import java.util.ArrayList;
import java.util.List;

// The settings file's lists: allow, each a stand-in with its reason; never, the targets refused whatever else allows
// them; and write_folders, each a folder with its reason.
final class ListedSettings {

    private static final SettingsEntries ALLOW_ENTRIES = new SettingsEntries("allow entry", "target",
            "what the stand-in is, for example '- target: localhost:8089' with"
                    + " 'reason: WireMock standing in for the postcode service' below it");
    private static final SettingsEntries WRITE_FOLDERS = new SettingsEntries("write_folders entry", "folder",
            "why the tests write there, for example '- folder: ~/.m2/repository' with"
                    + " 'reason: the tests install the library they build' below it");

    private ListedSettings() {
    }

    static List<String> allow(final Object value) {
        final List<String> allow = new ArrayList<>();
        for (final Object entry : SettingsEntries.list("allow", value, "stand-ins, each with a target and a reason")) {
            final int number = allow.size() + 1;
            final String target = ALLOW_ENTRIES.entry(number, entry);
            allow.add(SettingsEntries.noSpaces(ALLOW_ENTRIES.getName() + " " + number + "'s target", target));
        }
        return allow;
    }

    static List<String> never(final Object value) {
        final List<String> never = new ArrayList<>();
        for (final Object entry : SettingsEntries.list("never", value,
                "targets never to be reached, in the forms allow takes, such as '*.prod.example.com'")) {
            never.add(SettingsEntries.noSpaces("never entry", SettingsEntries.text("never entry", entry)));
        }
        return never;
    }

    static List<String> writeFolders(final Object value) {
        final List<String> folders = new ArrayList<>();
        for (final Object entry : SettingsEntries.list("write_folders", value,
                "folders, each with a folder and a reason")) {
            folders.add(WRITE_FOLDERS.entry(folders.size() + 1, entry));
        }
        return folders;
    }
}
