package org.jabref.gui.preferences;

import java.util.List;
import java.util.Set;
import java.util.prefs.Preferences;

import org.jabref.gui.entryeditor.EntryEditorTabModel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JabRefGuiPreferencesTest {

    private static final EntryEditorTabModel PREVIEW =
            new EntryEditorTabModel.BuiltInTab(EntryEditorTabModel.BuiltIn.PREVIEW, true);
    private static final EntryEditorTabModel MAIN =
            new EntryEditorTabModel.BuiltInTab(EntryEditorTabModel.BuiltIn.ALL_FIELDS, true);
    private static final EntryEditorTabModel SOURCE =
            new EntryEditorTabModel.BuiltInTab(EntryEditorTabModel.BuiltIn.SOURCE, true);

    @Test
    void storedTabOrderIsApplied() {
        List<EntryEditorTabModel> ordered = JabRefGuiPreferences.applyStoredTabOrder(
                List.of(PREVIEW, MAIN, SOURCE),
                List.of("SOURCE", "ALL_FIELDS"));

        assertEquals(List.of(PREVIEW, SOURCE, MAIN), ordered);
    }

    @Test
    void tabsUnknownToStoredOrderAreAppendedInDefaultOrder() {
        List<EntryEditorTabModel> ordered = JabRefGuiPreferences.applyStoredTabOrder(
                List.of(PREVIEW, MAIN, SOURCE),
                List.of("SOURCE"));

        assertEquals(List.of(PREVIEW, SOURCE, MAIN), ordered);
    }

    @Test
    void duplicateCustomTabNamesAreAllKept() {
        EntryEditorTabModel first = new EntryEditorTabModel.CustomizedFieldsTab("General", List.of("keywords"));
        EntryEditorTabModel second = new EntryEditorTabModel.CustomizedFieldsTab("General", List.of("doi"));

        List<EntryEditorTabModel> ordered = JabRefGuiPreferences.applyStoredTabOrder(
                List.of(PREVIEW, MAIN, first, second),
                List.of("custom:General", "ALL_FIELDS"));

        // The stored-order entry consumes the first duplicate; the second survives at the end.
        assertEquals(List.of(PREVIEW, first, MAIN, second), ordered);
    }

    // [utest->req~entry-editor.custom-tabs.extract-field~1]
    @Test
    void parseCustomTabsReadsPlainStringsAndExtractObjects() {
        assertEquals(
                List.of(new EntryEditorTabModel.CustomizedFieldsTab(
                        "My tab", List.of("author", "doi"), Set.of("doi"))),
                JabRefGuiPreferences.parseCustomTabs(
                        """
                                {"My tab":["author",{"pattern":"doi","extract":true}]}
                                """));
    }

    @Test
    void readingSpeedPreferenceIsSaved() {
        Preferences store = Preferences.userRoot().node("/org/jabref");
        String key = "readingSpeedMinutesPerPage";
        String previousValue = store.get(key, null);

        try {
            JabRefGuiPreferences preferences = new JabRefGuiPreferences();
            preferences.getMainTablePreferences().setReadingSpeedMinutesPerPage(2.5);

            assertEquals(2.5, store.getDouble(key, -1.0));
        } finally {
            if (previousValue == null) {
                store.remove(key);
            } else {
                store.put(key, previousValue);
            }
        }
    }

    @Test
    void readingSpeedPreferenceIsLoadedFromStorage() {
        Preferences store = Preferences.userRoot().node("/org/jabref");
        String key = "readingSpeedMinutesPerPage";
        String previousValue = store.get(key, null);

        try {
            store.putDouble(key, 3.5);

            JabRefGuiPreferences preferences = new JabRefGuiPreferences();

            assertEquals(3.5,
                    preferences.getMainTablePreferences().getReadingSpeedMinutesPerPage());
        } finally {
            if (previousValue == null) {
                store.remove(key);
            } else {
                store.put(key, previousValue);
            }
        }
    }
}
