package org.jabref.gui.maintable;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;

public class MainTablePreferences {
    private static final double DEFAULT_READING_SPEED = 4.0;

    private final ColumnPreferences columnPreferences;
    private final BooleanProperty resizeColumnsToFit = new SimpleBooleanProperty();
    private final BooleanProperty extraFileColumnsEnabled = new SimpleBooleanProperty();
    private final DoubleProperty readingSpeedMinutesPerPage = new SimpleDoubleProperty(DEFAULT_READING_SPEED);

    public MainTablePreferences(ColumnPreferences columnPreferences,
                                boolean resizeColumnsToFit,
                                boolean extraFileColumnsEnabled) {
        this.columnPreferences = columnPreferences;
        this.resizeColumnsToFit.set(resizeColumnsToFit);
        this.extraFileColumnsEnabled.set(extraFileColumnsEnabled);
    }

    /// Creates Object with default values
    private MainTablePreferences() {
        this(
                ColumnPreferences.getDefault(),               // Default column preferences
                false,                                        // Default resize columns to fit
                false                                         // Default extra file columns disabled
        );
    }

    public static MainTablePreferences getDefault() {
        return new MainTablePreferences();
    }

    public ColumnPreferences getColumnPreferences() {
        return columnPreferences;
    }

    public boolean getResizeColumnsToFit() {
        return resizeColumnsToFit.get();
    }

    public BooleanProperty resizeColumnsToFitProperty() {
        return resizeColumnsToFit;
    }

    public void setResizeColumnsToFit(boolean resizeColumnsToFit) {
        this.resizeColumnsToFit.set(resizeColumnsToFit);
    }

    public boolean getExtraFileColumnsEnabled() {
        return extraFileColumnsEnabled.get();
    }

    public BooleanProperty extraFileColumnsEnabledProperty() {
        return extraFileColumnsEnabled;
    }

    public void setExtraFileColumnsEnabled(boolean extraFileColumnsEnabled) {
        this.extraFileColumnsEnabled.set(extraFileColumnsEnabled);
    }

    public double getReadingSpeedMinutesPerPage() {
        return readingSpeedMinutesPerPage.get();
    }

    public DoubleProperty readingSpeedMinutesPerPageProperty() {
        return readingSpeedMinutesPerPage;
    }

    public void setReadingSpeedMinutesPerPage(double value) {
        readingSpeedMinutesPerPage.set(value);
    }
}
