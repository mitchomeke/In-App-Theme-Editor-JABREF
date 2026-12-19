package org.jabref.gui.preferences.general;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.scene.paint.Color;

import org.jabref.gui.DialogService;
import org.jabref.gui.StateManager;
import org.jabref.gui.WorkspacePreferences;
import org.jabref.gui.edit.CopyToPreferences;
import org.jabref.gui.theme.StyleSheet;
import org.jabref.gui.theme.ThemeColorScheme;
import org.jabref.gui.theme.ThemeContrast;
import org.jabref.gui.theme.ThemeManager;
import org.jabref.gui.theme.ThemePreset;
import org.jabref.gui.util.FileDialogConfiguration;
import org.jabref.gui.welcome.DonationPreferences;
import org.jabref.http.manager.HttpServerManager;
import org.jabref.languageserver.controller.LanguageServerController;
import org.jabref.logic.FilePreferences;
import org.jabref.logic.InternalPreferences;
import org.jabref.logic.LibraryPreferences;
import org.jabref.logic.UiMessageHandler;
import org.jabref.logic.l10n.Language;
import org.jabref.logic.net.ssl.SSLPreferences;
import org.jabref.logic.remote.RemotePreferences;
import org.jabref.logic.remote.server.RemoteListenerServerManager;
import org.jabref.logic.search.SearchPreferences;
import org.jabref.model.database.BibDatabaseMode;
import org.jabref.gui.preferences.GuiPreferences;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeneralTabViewModelTest {

    private DialogService dialogService;
    private GuiPreferences preferences;
    private WorkspacePreferences workspacePreferences;
    private InternalPreferences internalPreferences;
    private ThemeManager themeManager;
    private GeneralTabViewModel viewModel;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        dialogService = mock(DialogService.class);
        preferences = mock(GuiPreferences.class);
        workspacePreferences = mock(WorkspacePreferences.class);
        internalPreferences = mock(InternalPreferences.class);
        themeManager = mock(ThemeManager.class);

        LibraryPreferences libraryPreferences = mock(LibraryPreferences.class);
        FilePreferences filePreferences = mock(FilePreferences.class);
        SearchPreferences searchPreferences = mock(SearchPreferences.class);
        RemotePreferences remotePreferences = mock(RemotePreferences.class);
        CopyToPreferences copyToPreferences = mock(CopyToPreferences.class);
        DonationPreferences donationPreferences = mock(DonationPreferences.class);
        SSLPreferences sslPreferences = mock(SSLPreferences.class);

        when(preferences.getWorkspacePreferences()).thenReturn(workspacePreferences);
        when(preferences.getLibraryPreferences()).thenReturn(libraryPreferences);
        when(preferences.getFilePreferences()).thenReturn(filePreferences);
        when(preferences.getSearchPreferences()).thenReturn(searchPreferences);
        when(preferences.getRemotePreferences()).thenReturn(remotePreferences);
        when(preferences.getCopyToPreferences()).thenReturn(copyToPreferences);
        when(preferences.getDonationPreferences()).thenReturn(donationPreferences);
        when(preferences.getSSLPreferences()).thenReturn(sslPreferences);
        when(preferences.getInternalPreferences()).thenReturn(internalPreferences);

        when(workspacePreferences.getLanguage()).thenReturn(Language.ENGLISH);
        when(workspacePreferences.getTheme()).thenReturn(ThemePreset.JABREF);
        when(workspacePreferences.getColorScheme()).thenReturn(ThemeColorScheme.LIGHT);
        when(workspacePreferences.getCustomTheme()).thenReturn(Optional.empty());
        when(workspacePreferences.getMainFontSize()).thenReturn(11);
        when(libraryPreferences.getDefaultBibDatabaseMode()).thenReturn(BibDatabaseMode.BIBTEX);
        when(filePreferences.getBackupDirectory()).thenReturn(tempDir);
        when(internalPreferences.getLastPreferencesExportPath()).thenReturn(tempDir);
        when(sslPreferences.getTruststorePath()).thenReturn(tempDir.resolve("truststore.jks"));

        viewModel = new GeneralTabViewModel(
                dialogService,
                preferences,
                mock(HttpServerManager.class),
                mock(LanguageServerController.class),
                mock(UiMessageHandler.class),
                mock(RemoteListenerServerManager.class),
                mock(StateManager.class),
                themeManager
        );
    }

    @Test
    void setValuesLoadsDefaultsWithoutTriggeringPrematureLivePreview() {
        viewModel.setValues();

        verify(themeManager, times(1)).clearLivePreview();
        verify(themeManager, never()).applyLivePreview(any());
        assertTrue(viewModel.getContrastFailures().isEmpty());
    }

    @Test
    void setValuesLoadsExistingCustomCssThemeWhenPresent() throws IOException {
        Path customCss = tempDir.resolve("existing-custom.css");
        Files.writeString(customCss, ".root { -jr-base: #121212; -jr-background: #121212; }");
        Optional<StyleSheet> styleSheet = StyleSheet.create(customCss.toString());
        when(workspacePreferences.getCustomTheme()).thenReturn(styleSheet);

        viewModel.setValues();

        assertTrue(viewModel.customThemeEnabledProperty().get());
        assertEquals(customCss.toString(), viewModel.customPathToThemeProperty().get());
        verify(themeManager, never()).applyLivePreview(any());
    }

    @Test
    void editingColorTriggersLivePreviewAndUpdatesContrastFailures() {
        viewModel.setValues();
        String fgToken = ThemeContrast.PAIRS.getFirst().foregroundToken();
        String bgToken = ThemeContrast.PAIRS.getFirst().backgroundToken();

        // Set identical colors to force a 1.0:1 contrast failure
        viewModel.getEditableTheme().getColorOfToken(fgToken).set(Color.WHITE);
        viewModel.getEditableTheme().getColorOfToken(bgToken).set(Color.WHITE);

        verify(themeManager, atLeastOnce()).applyLivePreview(viewModel.getEditableTheme());
        assertFalse(viewModel.getContrastFailures().isEmpty());
    }

    @Test
    void clearLivePreviewDelegatesToThemeManagerOnCancel() {
        viewModel.clearLivePreview();

        verify(themeManager, times(1)).clearLivePreview();
    }

    @Test
    void storeSettingsPersistsModifiedThemeAndNotifiesContrastFailureCount() {
        viewModel.setValues();
        String fgToken = ThemeContrast.PAIRS.getFirst().foregroundToken();
        String bgToken = ThemeContrast.PAIRS.getFirst().backgroundToken();
        viewModel.getEditableTheme().getColorOfToken(fgToken).set(Color.WHITE);
        viewModel.getEditableTheme().getColorOfToken(bgToken).set(Color.WHITE);

        viewModel.storeSettings();

        assertTrue(viewModel.customThemeEnabledProperty().get());
        verify(workspacePreferences).setCustomTheme(any());
        verify(themeManager).reloadCustomTheme();
        verify(dialogService).notify(contains("color pair(s) have insufficient contrast"));
    }

    @Test
    void applySuggestedFixForTokenResolvesContrastFailureByChangingLightness() {
        viewModel.setValues();
        String fgToken = ThemeContrast.PAIRS.getFirst().foregroundToken();
        String bgToken = ThemeContrast.PAIRS.getFirst().backgroundToken();
        viewModel.getEditableTheme().getColorOfToken(fgToken).set(Color.rgb(245, 245, 245));
        viewModel.getEditableTheme().getColorOfToken(bgToken).set(Color.WHITE);
        assertFalse(viewModel.getContrastFailures().isEmpty());

        viewModel.applySuggestedFixForToken(fgToken);

        boolean stillFailingForToken = viewModel.getContrastFailures().stream()
                                                .anyMatch(f -> f.pair().foregroundToken().equals(fgToken));
        assertFalse(stillFailingForToken);
    }

    @Test
    void applySuggestedFixShowsWarningWhenNoSingleLightnessSatisfiesAllBackgrounds() {
        viewModel.setValues();

        Optional<String> multiBgFgToken = ThemeContrast.PAIRS.stream()
                                                             .map(ThemeContrast.ContrastPair::foregroundToken)
                                                             .filter(fg -> ThemeContrast.PAIRS.stream()
                                                                                              .filter(p -> p.foregroundToken().equals(fg))
                                                                                              .map(ThemeContrast.ContrastPair::backgroundToken)
                                                                                              .distinct()
                                                                                              .count() >= 2)
                                                             .findFirst();

        if (multiBgFgToken.isPresent()) {
            String fg = multiBgFgToken.get();
            var bgTokens = ThemeContrast.PAIRS.stream()
                                              .filter(p -> p.foregroundToken().equals(fg))
                                              .map(ThemeContrast.ContrastPair::backgroundToken)
                                              .distinct()
                                              .toList();

            // Mid-light and mid-dark backgrounds are too close in luminance for any single
            // lightness value of fg to reach >= 4.5:1 against both simultaneously
            viewModel.getEditableTheme().getColorOfToken(fg).set(Color.rgb(128, 128, 128));
            viewModel.getEditableTheme().getColorOfToken(bgTokens.get(0)).set(Color.rgb(200, 200, 200));
            viewModel.getEditableTheme().getColorOfToken(bgTokens.get(1)).set(Color.rgb(55, 55, 55));

            viewModel.applySuggestedFixForToken(fg);

            verify(dialogService).showWarningDialogAndWait(any(), any());
        }
    }



    @Test
    void exportCssFileWritesCurrentThemeToSelectedPath() throws IOException {
        viewModel.setValues();
        Path exportPath = tempDir.resolve("exported-theme.css");
        when(dialogService.showFileSaveDialog(any())).thenReturn(Optional.of(exportPath));

        viewModel.exportCSSFile();

        assertTrue(Files.exists(exportPath));
        assertFalse(Files.readString(exportPath).isBlank());
        verify(dialogService).notify(contains("Exported theme to"));
    }

    @Test
    void storeSettingsRegressionClearsCustomThemeWhenDisabledAndUnmodified() {
        viewModel.setValues();
        viewModel.customThemeEnabledProperty().set(false);
        viewModel.customPathToThemeProperty().set("");

        viewModel.storeSettings();

        verify(workspacePreferences).setCustomTheme(Optional.empty());
        verify(themeManager).reloadCustomTheme();
    }
}
