package org.jabref.gui.maintable.columns;

import org.jabref.logic.l10n.Localization;

import org.jspecify.annotations.NullMarked;

// Formats estimated reading time using a configurable reading speed.
@NullMarked
final class ReadingTimeFormatter {
    private ReadingTimeFormatter() {
    }

    static String format(int pageCount) {
        return format(pageCount, 4.0);
    }

    static String format(int pageCount, double minutesPerPage) {
        long totalMinutes = (long) Math.ceil(pageCount * minutesPerPage);

        long hours = totalMinutes / 60;
        long remainingMinutes = totalMinutes % 60;

        if (hours == 0) {
            return Localization.lang("%0 min", totalMinutes);
        }

        if (remainingMinutes == 0) {
            return Localization.lang("%0 h", hours);
        }

        return Localization.lang("%0 h %1 min", hours, remainingMinutes);
    }
}
