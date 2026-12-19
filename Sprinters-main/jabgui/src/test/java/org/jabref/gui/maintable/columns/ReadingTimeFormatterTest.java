package org.jabref.gui.maintable.columns;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NullMarked
class ReadingTimeFormatterTest {

    @Test
    void formatsMinutes() {
        assertEquals("48 min", ReadingTimeFormatter.format(12));
    }

    @Test
    void formatsFullHours() {
        assertEquals("1 h", ReadingTimeFormatter.format(15));
    }

    @Test
    void formatsHoursAndMinutes() {
        assertEquals("1 h 12 min", ReadingTimeFormatter.format(18));
    }

    @Test
    void formatsZeroPages() {
        assertEquals("0 min", ReadingTimeFormatter.format(0));
    }

    @Test
    void formatsReadingTimeWithCustomSpeed() {
        assertEquals("25 min", ReadingTimeFormatter.format(10, 2.5));
    }

    @Test
    void roundsReadingTimeUpToFullMinutes() {
        assertEquals("18 min", ReadingTimeFormatter.format(7, 2.5));
    }

    @Test
    void formatsFullHoursWithCustomSpeed() {
        assertEquals("1 h", ReadingTimeFormatter.format(20, 3.0));
    }

    @Test
    void formatsHoursAndMinutesWithCustomSpeed() {
        assertEquals("1 h 15 min", ReadingTimeFormatter.format(30, 2.5));
    }
}
