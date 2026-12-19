package org.jabref.gui.preferences.table;

import java.util.List;

import org.jabref.gui.DialogService;
import org.jabref.gui.frame.ExternalApplicationsPreferences;
import org.jabref.gui.maintable.ColumnPreferences;
import org.jabref.gui.maintable.MainTableColumnModel;
import org.jabref.gui.maintable.MainTablePreferences;
import org.jabref.gui.maintable.NameDisplayPreferences;
import org.jabref.gui.maintable.NameDisplayPreferences.AbbreviationStyle;
import org.jabref.gui.maintable.NameDisplayPreferences.DisplayStyle;
import org.jabref.gui.specialfields.SpecialFieldsPreferences;
import org.jabref.gui.testutils.JavaFxExtension;
import org.jabref.model.entry.field.StandardField;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@NullMarked
@ExtendWith(JavaFxExtension.class)
class TableTabViewModelTest {

    @Test
    void insertColumnInListIgnoresReservedColumns() {
        MainTablePreferences mainTablePreferences = new MainTablePreferences(new ColumnPreferences(List.of(), List.of()), false, false);
        TableTabViewModel viewModel = newTableTabViewModel(mainTablePreferences);
        viewModel.addColumnProperty().set(MainTableColumnModel.parse("match_category"));

        viewModel.insertColumnInList();

        assertEquals(List.of(), viewModel.columnsListProperty().get());
    }

    @Test
    void storeSettingsFiltersReservedColumns() {
        MainTablePreferences mainTablePreferences = new MainTablePreferences(new ColumnPreferences(List.of(), List.of()), false, false);
        TableTabViewModel viewModel = newTableTabViewModel(mainTablePreferences);
        MainTableColumnModel titleColumn = new MainTableColumnModel(MainTableColumnModel.Type.NORMALFIELD, StandardField.TITLE.getName());
        MainTableColumnModel reservedColumn = new MainTableColumnModel(MainTableColumnModel.Type.MATCH_CATEGORY);

        viewModel.columnsListProperty().addAll(titleColumn, reservedColumn);
        viewModel.storeSettings();

        assertEquals(List.of(titleColumn), mainTablePreferences.getColumnPreferences().getColumns());
    }

    private TableTabViewModel newTableTabViewModel(MainTablePreferences mainTablePreferences) {
        NameDisplayPreferences namePreferences = mock(NameDisplayPreferences.class);

        when(namePreferences.getDisplayStyle()).thenReturn(DisplayStyle.AS_IS);
        when(namePreferences.getAbbreviationStyle()).thenReturn(AbbreviationStyle.NONE);

        return new TableTabViewModel(
                mock(DialogService.class),
                mock(SpecialFieldsPreferences.class),
                namePreferences,
                mainTablePreferences,
                mock(ExternalApplicationsPreferences.class));
    }

    @Test
    void readingSpeedIsLoadedIntoSettingsField() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        preferences.setReadingSpeedMinutesPerPage(2.5);

        TableTabViewModel viewModel = newTableTabViewModel(preferences);
        viewModel.setValues();

        assertEquals("2.5", viewModel.readingSpeedProperty().get());
    }

    @Test
    void readingSpeedIsSavedFromSettingsField() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        TableTabViewModel viewModel = newTableTabViewModel(preferences);
        viewModel.setValues();

        viewModel.readingSpeedProperty().set("3.5");
        viewModel.storeSettings();

        assertEquals(3.5, preferences.getReadingSpeedMinutesPerPage());
    }

    @Test
    void acceptsMinimumReadingSpeed() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        TableTabViewModel viewModel = newTableTabViewModel(preferences);

        viewModel.readingSpeedProperty().set("0.5");
        viewModel.storeSettings();

        assertEquals(0.5, preferences.getReadingSpeedMinutesPerPage());
    }

    @Test
    void acceptsMaximumReadingSpeed() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        TableTabViewModel viewModel = newTableTabViewModel(preferences);

        viewModel.readingSpeedProperty().set("60");
        viewModel.storeSettings();

        assertEquals(60.0, preferences.getReadingSpeedMinutesPerPage());
    }

    @Test
    void rejectsInvalidReadingSpeedWithoutChangingPreference() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        TableTabViewModel viewModel = newTableTabViewModel(preferences);

        String[] invalidValues = {
                "", " ", "abc", "0.4", "60.1",
                "-1", "NaN", "Infinity"
        };

        for (String invalidValue : invalidValues) {
            viewModel.readingSpeedProperty().set(invalidValue);
            viewModel.storeSettings();

            assertEquals(4.0, preferences.getReadingSpeedMinutesPerPage(),
                    "Invalid value should not be saved: " + invalidValue);
        }
    }

    @Test
    void preservesPreviousReadingSpeedWhenInputIsInvalid() {
        MainTablePreferences preferences = MainTablePreferences.getDefault();
        TableTabViewModel viewModel = newTableTabViewModel(preferences);

        viewModel.readingSpeedProperty().set("2.5");
        viewModel.storeSettings();

        assertEquals(2.5, preferences.getReadingSpeedMinutesPerPage());

        viewModel.readingSpeedProperty().set("abc");
        viewModel.storeSettings();

        assertEquals(2.5, preferences.getReadingSpeedMinutesPerPage());
    }
}
