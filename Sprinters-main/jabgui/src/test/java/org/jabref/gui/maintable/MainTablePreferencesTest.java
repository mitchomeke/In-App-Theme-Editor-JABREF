
package org.jabref.gui.maintable;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainTablePreferencesTest {

    @Test
    void defaultReadingSpeedIsFourMinutesPerPage() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();

        assertEquals(4.0, preferences.getReadingSpeedMinutesPerPage());
    }

    @Test
    void readingSpeedCanBeChanged() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();

        preferences.setReadingSpeedMinutesPerPage(2.5);

        assertEquals(2.5, preferences.getReadingSpeedMinutesPerPage());
        assertEquals(2.5, preferences.readingSpeedMinutesPerPageProperty().get());
    }
}
