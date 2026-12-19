package org.jabref.gui.preferences.general;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ListProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyListProperty;
import javafx.beans.property.ReadOnlyListWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.SpinnerValueFactory;

import org.jabref.gui.DialogService;
import org.jabref.gui.StateManager;
import org.jabref.gui.WorkspacePreferences;
import org.jabref.gui.desktop.os.NativeDesktop;
import org.jabref.gui.preferences.GuiPreferences;
import org.jabref.gui.preferences.PreferenceTabViewModel;
import org.jabref.gui.remote.CLIMessageHandler;
import org.jabref.gui.theme.EditableTheme;
import org.jabref.gui.theme.StyleSheet;
import org.jabref.gui.theme.ThemeColorScheme;
import org.jabref.gui.theme.ThemeContrast;
import org.jabref.gui.theme.ThemeManager;
import org.jabref.gui.theme.ThemePreset;
import org.jabref.gui.util.DirectoryDialogConfiguration;
import org.jabref.gui.util.FileDialogConfiguration;
import org.jabref.http.manager.HttpServerManager;
import org.jabref.languageserver.controller.LanguageServerController;
import org.jabref.logic.FilePreferences;
import org.jabref.logic.LibraryPreferences;
import org.jabref.logic.UiMessageHandler;
import org.jabref.logic.l10n.Language;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.net.ssl.TrustStoreManager;
import org.jabref.logic.remote.RemotePreferences;
import org.jabref.logic.remote.RemoteUtil;
import org.jabref.logic.remote.server.RemoteListenerServerManager;
import org.jabref.logic.search.SearchPreferences;
import org.jabref.logic.util.StandardFileType;
import org.jabref.logic.util.strings.StringUtil;
import org.jabref.model.database.BibDatabaseMode;

import de.saxsys.mvvmfx.utils.validation.CompositeValidator;
import de.saxsys.mvvmfx.utils.validation.FunctionBasedValidator;
import de.saxsys.mvvmfx.utils.validation.ValidationMessage;
import de.saxsys.mvvmfx.utils.validation.ValidationStatus;
import de.saxsys.mvvmfx.utils.validation.Validator;

public class GeneralTabViewModel implements PreferenceTabViewModel {

    protected static SpinnerValueFactory<Integer> fontSizeValueFactory =
            new SpinnerValueFactory.IntegerSpinnerValueFactory(8, 20);
    // this automatically sets a path when a user creates a custom theme for saving, rather than having them choose a path
    // by themselves.
    private static final Path SAVED_EDITOR_THEME_PATH =
            Path.of(System.getProperty("user.home"), ".jabref", "custom-editor-theme.css");

    private final ReadOnlyListProperty<Language> languagesListProperty =
            new ReadOnlyListWrapper<>(FXCollections.observableArrayList(Language.getSorted()));
    private final ObjectProperty<Language> selectedLanguageProperty = new SimpleObjectProperty<>();

    private final ReadOnlyListProperty<ThemePreset> themesListProperty =
            new ReadOnlyListWrapper<>(FXCollections.observableArrayList(ThemePreset.values()));
    private final ObjectProperty<ThemePreset> selectedThemeProperty = new SimpleObjectProperty<>();

    private final ReadOnlyListProperty<ThemeColorScheme> colorSchemeListProperty =
            new ReadOnlyListWrapper<>(FXCollections.observableArrayList(ThemeColorScheme.values()));
    private final ObjectProperty<ThemeColorScheme> selectedThemeColorSchemeProperty = new SimpleObjectProperty<>();

    private final BooleanProperty customThemeEnabled = new SimpleBooleanProperty(false);
    private final StringProperty customPathToThemeProperty = new SimpleStringProperty("");

    private final BooleanProperty fontOverrideProperty = new SimpleBooleanProperty();
    private final StringProperty fontSizeProperty = new SimpleStringProperty();

    private final BooleanProperty openLastStartupProperty = new SimpleBooleanProperty();
    private final BooleanProperty showAdvancedHintsProperty = new SimpleBooleanProperty();
    private final BooleanProperty confirmDeleteProperty = new SimpleBooleanProperty();
    private final BooleanProperty shouldAskForIncludingCrossReferencesProperty = new SimpleBooleanProperty();
    private final BooleanProperty hideTabBarProperty = new SimpleBooleanProperty();
    private final BooleanProperty donationNeverShowProperty = new SimpleBooleanProperty();

    private final ListProperty<BibDatabaseMode> bibliographyModeListProperty = new SimpleListProperty<>();
    private final ObjectProperty<BibDatabaseMode> selectedBiblatexModeProperty = new SimpleObjectProperty<>();

    private final BooleanProperty alwaysReformatBibProperty = new SimpleBooleanProperty();
    private final BooleanProperty autosaveLocalLibraries = new SimpleBooleanProperty();

    private final BooleanProperty createBackupProperty = new SimpleBooleanProperty();
    private final StringProperty backupDirectoryProperty = new SimpleStringProperty("");

    private final BooleanProperty usePostgresSearchProperty = new SimpleBooleanProperty();

    private final DialogService dialogService;
    private final GuiPreferences preferences;
    private final WorkspacePreferences workspacePreferences;
    private final LibraryPreferences libraryPreferences;
    private final FilePreferences filePreferences;
    private final SearchPreferences searchPreferences;
    private final RemotePreferences remotePreferences;
    private final HttpServerManager httpServerManager;
    private final LanguageServerController languageServerController;
    private final UiMessageHandler uiMessageHandler;
    private final RemoteListenerServerManager remoteListenerServerManager;
    private final StateManager stateManager;

    private final Validator fontSizeValidator;
    private final Validator themeValidator;
    private final Validator themeColorSchemeValidator;

    private final List<String> restartWarning = new ArrayList<>();
    private final BooleanProperty remoteServerProperty = new SimpleBooleanProperty();
    private final StringProperty remotePortProperty = new SimpleStringProperty("");
    private final Validator remotePortValidator;
    private final BooleanProperty enableHttpServerProperty = new SimpleBooleanProperty();
    private final StringProperty httpPortProperty = new SimpleStringProperty("");
    private final Validator httpPortValidator;
    private final Validator languageServerPortValidator;
    private final BooleanProperty enableLanguageServerProperty = new SimpleBooleanProperty();
    private final StringProperty languageServerPortProperty = new SimpleStringProperty("");
    private final TrustStoreManager trustStoreManager;

    private final ThemeManager themeManager;
    private final EditableTheme editableTheme = new EditableTheme();
    private boolean editorModified = false;
    private boolean loadingEditorState = false;
    private final ObservableList<ThemeContrast.Failure> contrastFailures = FXCollections.observableArrayList();

    public GeneralTabViewModel(DialogService dialogService,
                               GuiPreferences preferences,
                               HttpServerManager httpServerManager,
                               LanguageServerController languageServerController,
                               UiMessageHandler uiMessageHandler,
                               RemoteListenerServerManager remoteListenerServerManager,
                               StateManager stateManager, ThemeManager themeManager) {
        this.themeManager = themeManager;
        // This class is now a listener to the editableTheme class, so whenever changes occur, it performs
        // a particular function. and this is the function.
        editableTheme.addListener(() -> {
            refreshContrastFailures();
            // if the editor isnt currently loading but this class has been notified about a change,
            // that means the change has already occurred so we apply the live preview of whatever change occured.
            if (!loadingEditorState) {
                editorModified = true;
                themeManager.applyLivePreview(editableTheme);
            }
        });
        this.dialogService = dialogService;
        this.preferences = preferences;
        this.workspacePreferences = preferences.getWorkspacePreferences();
        this.libraryPreferences = preferences.getLibraryPreferences();
        this.filePreferences = preferences.getFilePreferences();
        this.searchPreferences = preferences.getSearchPreferences();
        this.remotePreferences = preferences.getRemotePreferences();
        this.httpServerManager = httpServerManager;
        this.languageServerController = languageServerController;
        this.uiMessageHandler = uiMessageHandler;
        this.remoteListenerServerManager = remoteListenerServerManager;
        this.stateManager = stateManager;

        // Registered once: setValues() runs again on every import or reset of the preferences.
        selectedThemeColorSchemeProperty.addListener(_ -> refreshThemeNames());

        fontSizeValidator = new FunctionBasedValidator<>(
                fontSizeProperty,
                _ -> {
                    int fontSize;
                    try {
                        fontSize = Integer.parseInt(fontSizeProperty().get());
                    } catch (NumberFormatException _) {
                        return false;
                    }
                    return fontSize >= 8 && fontSize <= 20;
                },
                ValidationMessage.error("%s > %s %n %n %s".formatted(
                        Localization.lang("General"),
                        Localization.lang("Font settings"),
                        Localization.lang("You must enter an integer value higher than 8."))));

        themeValidator = new FunctionBasedValidator<>(
                selectedThemeProperty,
                Objects::nonNull,
                ValidationMessage.error("%s > %s %n %n %s".formatted(
                        Localization.lang("General"),
                        Localization.lang("Appearance"),
                        Localization.lang("Please set a theme."))));

        themeColorSchemeValidator = new FunctionBasedValidator<>(
                selectedThemeColorSchemeProperty,
                Objects::nonNull,
                ValidationMessage.error("%s > %s %n %n %s".formatted(
                        Localization.lang("General"),
                        Localization.lang("Appearance"),
                        Localization.lang("Please set a color scheme."))));

        remotePortValidator = new FunctionBasedValidator<>(
                remotePortProperty,
                RemoteUtil::isStringUserPort,
                ValidationMessage.error("%s > %s %n %n %s".formatted(
                        Localization.lang("Network"),
                        Localization.lang("Remote operation"),
                        Localization.lang("You must enter an integer value in the interval 1025-65535"))));

        httpPortValidator = new FunctionBasedValidator<>(
                httpPortProperty,
                RemoteUtil::isStringUserPort,
                ValidationMessage.error("%s".formatted(Localization.lang("You must enter an integer value in the interval 1025-65535"))));

        languageServerPortValidator = new FunctionBasedValidator<>(
                languageServerPortProperty,
                RemoteUtil::isStringUserPort,
                ValidationMessage.error(Localization.lang("You must enter an integer value in the interval 1025-65535")));

        this.trustStoreManager = new TrustStoreManager(preferences.getSSLPreferences().getTruststorePath());
    }

    public ValidationStatus remotePortValidationStatus() {
        return remotePortValidator.getValidationStatus();
    }

    public ValidationStatus httpPortValidationStatus() {
        return httpPortValidator.getValidationStatus();
    }

    public ValidationStatus languageServerPortValidationStatus() {
        return languageServerPortValidator.getValidationStatus();
    }

    public EditableTheme getEditableTheme() {
        return editableTheme;
    }

    private void refreshContrastFailures() {
        contrastFailures.setAll(ThemeContrast.findFailures(editableTheme));
    }

    public ObservableList<ThemeContrast.Failure> getContrastFailures() {
        return contrastFailures;
    }

    public void applySuggestedFixForToken(String foregroundToken) {
        List<ThemeContrast.Failure> tokenFailures = ThemeContrast.findFailures(editableTheme).stream()
                                                                 .filter(f -> f.pair().foregroundToken().equals(foregroundToken))
                                                                 .toList();

        Optional<javafx.scene.paint.Color> validForAll = Optional.empty();
        for (ThemeContrast.Failure failure : tokenFailures) {
            Optional<javafx.scene.paint.Color> candidate = ThemeContrast.suggestFix(editableTheme, failure.pair());
            if (candidate.isPresent()) {
                javafx.scene.paint.Color color = candidate.get();
                boolean passesAll = tokenFailures.stream()
                                                 .allMatch(other -> org.jabref.gui.theme.Contrast.contrastRatio(
                                                         color,
                                                         editableTheme.getColorOfToken(other.pair().backgroundToken()).get())
                                                         >= ThemeContrast.MIN_RATIO);
                if (passesAll) {
                    validForAll = Optional.of(color);
                    break;
                }
            }
        }

        if (validForAll.isPresent()) {
            editableTheme.getColorOfToken(foregroundToken).set(validForAll.get());
        } else if (!tokenFailures.isEmpty()) {
            dialogService.showWarningDialogAndWait(
                    Localization.lang("Suggest fix"),
                    Localization.lang("Could not reach enough contrast against every background by changing lightness only."));
        }
    }

    public void LoadLightThemeDefaults() {
        editableTheme.loadLightDefaults();
    }

    public void LoadDarkThemeDefaults() {
        editableTheme.loadDarkDefaults();
    }

    // this function basically updates the UI model to the current application settings.
    @Override
    public void setValues() {
        // clears the current live preview and sets the loading state to true
        // so that we start from an initial state when we open the preferences tab.
        // and loading state to true so that no changes occur while we set the current theme values.
        themeManager.clearLivePreview();
        loadingEditorState = true;
        try {
            // getting the existing custom theme (if theres one) from memory
            boolean loadedFromCustom = false;
            Optional<StyleSheet> existingCustom = workspacePreferences.getCustomTheme();
            if (existingCustom.isPresent()) {
                try {
                    Path cssPath = Path.of(existingCustom.get().getName());
                    String css = java.nio.file.Files.readString(cssPath);
                    // loading the gotten custom theme and setting it to our current editable theme.
                    editableTheme.loadFromCss(css);
                    loadedFromCustom = true;
                    // if no custom theme was found, we fall back into either the light mode or the dark mode.
                } catch (java.nio.file.InvalidPathException | IOException _) {
                    // Fall back to default theme colors below
                }
            }

            if (!loadedFromCustom) {
                if (workspacePreferences.getColorScheme() == ThemeColorScheme.DARK) {
                    editableTheme.loadDarkDefaults();
                } else {
                    editableTheme.loadLightDefaults();
                }
            }
            // initializing the state after changes have taken place,
            // this is done so that when the listener fires, a live preview doesnt load an
            // unfinished edit.
        } finally {
            loadingEditorState = false;
            editorModified = false;
        }

        selectedLanguageProperty.setValue(workspacePreferences.getLanguage());

        selectedThemeProperty.setValue(workspacePreferences.getTheme());
        selectedThemeColorSchemeProperty.setValue(workspacePreferences.getColorScheme());
        customThemeEnabled.setValue(workspacePreferences.getCustomTheme().isPresent());
        customPathToThemeProperty.setValue(workspacePreferences.getCustomTheme().map(StyleSheet::getName).orElse(""));

        fontOverrideProperty.setValue(workspacePreferences.shouldOverrideDefaultFontSize());
        fontSizeProperty.setValue(String.valueOf(workspacePreferences.getMainFontSize()));

        openLastStartupProperty.setValue(workspacePreferences.shouldOpenLastEdited());
        showAdvancedHintsProperty.setValue(workspacePreferences.shouldShowAdvancedHints());

        confirmDeleteProperty.setValue(workspacePreferences.shouldConfirmDelete());
        shouldAskForIncludingCrossReferencesProperty.setValue(preferences.getCopyToPreferences().getShouldAskForIncludingCrossReferences());
        hideTabBarProperty.setValue(workspacePreferences.shouldHideTabBar());
        donationNeverShowProperty.setValue(preferences.getDonationPreferences().isNeverShowAgain());

        bibliographyModeListProperty.setValue(FXCollections.observableArrayList(BibDatabaseMode.values()));
        selectedBiblatexModeProperty.setValue(libraryPreferences.getDefaultBibDatabaseMode());

        alwaysReformatBibProperty.setValue(libraryPreferences.shouldAlwaysReformatOnSave());
        autosaveLocalLibraries.setValue(libraryPreferences.shouldAutoSave());

        createBackupProperty.setValue(filePreferences.shouldCreateBackup());
        backupDirectoryProperty.setValue(filePreferences.getBackupDirectory().toString());

        usePostgresSearchProperty.setValue(searchPreferences.shouldUsePostgresSearch());

        remoteServerProperty.setValue(remotePreferences.shouldEnableRemoteServer());
        remotePortProperty.setValue(String.valueOf(remotePreferences.getRemoteServerPort()));

        enableHttpServerProperty.setValue(remotePreferences.shouldEnableHttpServer());
        httpPortProperty.setValue(String.valueOf(remotePreferences.getHttpServerPort()));

        enableLanguageServerProperty.setValue(remotePreferences.shouldEnableLanguageServer());
        languageServerPortProperty.setValue(String.valueOf(remotePreferences.getLanguageServerPort()));
    }

    @Override
    public void storeSettings() {
        Language newLanguage = selectedLanguageProperty.getValue();
        if (newLanguage != workspacePreferences.getLanguage()) {
            workspacePreferences.setLanguage(newLanguage);
            Localization.setLanguage(newLanguage);
            restartWarning.add(Localization.lang("Changed language to %0", newLanguage.getDisplayName()));
        }

        workspacePreferences.setShouldOverrideDefaultFontSize(fontOverrideProperty.getValue());
        workspacePreferences.setMainFontSize(Integer.parseInt(fontSizeProperty.getValue()));

        workspacePreferences.setTheme(selectedThemeProperty.get());
        workspacePreferences.setColorScheme(selectedThemeColorSchemeProperty.get());

        // if the editor is modified, we save the custom theme to memory.
        if (editorModified) {
            try {
                editableTheme.writeToFile(SAVED_EDITOR_THEME_PATH);
                customThemeEnabled.set(true);
                customPathToThemeProperty.set(SAVED_EDITOR_THEME_PATH.toAbsolutePath().toString());
                int failingPairs = ThemeContrast.findFailures(editableTheme).size();
                dialogService.notify(Localization.lang(
                        "Theme saved. %0 color pair(s) have insufficient contrast.",
                        String.valueOf(failingPairs)));
            } catch (IOException e) {
                dialogService.showErrorDialogAndWait(Localization.lang("Could not save custom theme."), e);
            }
        }

        // we get the path of the existing custom theme.
        String customTheme = customPathToThemeProperty.getValue();
        // if the customTheme checkbox is enabled and the path isnt blank
        if (customThemeEnabled.get() && !StringUtil.isBlank(customTheme)) {
            // we use a styleSheet wrapper to wrap around the customTheme, and
            // saves that path string into jabref's preferences so jabref remembers
            // which css file to load later.
            workspacePreferences.setCustomTheme(StyleSheet.create(customTheme));
        } else {
            // if the customTheme checkbox was not set or the path string was blank,
            // we fall back to either the light theme or dark theme.
            workspacePreferences.setCustomTheme(Optional.empty());
        }
        // this reloads the custom theme from disk into RAM which updates whatever changes happened to the custom theme file in RAM.
        themeManager.reloadCustomTheme();

        // the editorModified is initialized back to false for next use.
        editorModified = false;

        workspacePreferences.setOpenLastEdited(openLastStartupProperty.getValue());
        workspacePreferences.setShowAdvancedHints(showAdvancedHintsProperty.getValue());

        workspacePreferences.setConfirmDelete(confirmDeleteProperty.getValue());
        preferences.getCopyToPreferences().setShouldAskForIncludingCrossReferences(shouldAskForIncludingCrossReferencesProperty.getValue());
        workspacePreferences.setHideTabBar(confirmHideTabBarProperty().getValue());
        preferences.getDonationPreferences().setNeverShowAgain(donationNeverShowProperty.getValue());

        libraryPreferences.setDefaultBibDatabaseMode(selectedBiblatexModeProperty.getValue());

        libraryPreferences.setAlwaysReformatOnSave(alwaysReformatBibProperty.getValue());
        libraryPreferences.setAutoSave(autosaveLocalLibraries.getValue());

        filePreferences.setCreateBackup(createBackupProperty.getValue());
        filePreferences.setBackupDirectory(Path.of(backupDirectoryProperty.getValue()));

        searchPreferences.setUsePostgresSearch(usePostgresSearchProperty.getValue());

        getPortAsInt(remotePortProperty.getValue()).ifPresent(newPort -> {
            if (remotePreferences.isDifferentRemoteServerPort(newPort)) {
                remotePreferences.setRemoteServerPort(newPort);
            }
        });

        CLIMessageHandler messageHandler = new CLIMessageHandler(uiMessageHandler, preferences);
        // stop in all cases, because the port might have changed
        remoteListenerServerManager.stop();
        if (remoteServerProperty.getValue()) {
            remotePreferences.setEnableRemoteServer(true);
            remoteListenerServerManager.openAndStart(messageHandler, remotePreferences.getRemoteServerPort());
        } else {
            remotePreferences.setEnableRemoteServer(false);
            remoteListenerServerManager.stop();
        }

        getPortAsInt(httpPortProperty.getValue()).ifPresent(newPort -> {
            if (remotePreferences.isDifferentHttpServerPort(newPort)) {
                remotePreferences.setHttpServerPort(newPort);
            }
        });

        getPortAsInt(languageServerPortProperty.getValue()).ifPresent(newPort -> {
            if (remotePreferences.isDifferentLanguageServerPort(newPort)) {
                remotePreferences.setLanguageServerPort(newPort);
            }
        });

        // stop in all cases, because the port might have changed
        httpServerManager.stop();
        if (enableHttpServerProperty.getValue()) {
            remotePreferences.setEnableHttpServer(true);
            URI uri = remotePreferences.getHttpServerUri();
            httpServerManager.start(preferences, stateManager, uiMessageHandler, uri);
        } else {
            remotePreferences.setEnableHttpServer(false);
            httpServerManager.stop();
        }

        // stop in all cases, because the port might have changed (or other settings that can't be easily tracked https://github.com/JabRef/jabref/pull/13697#discussion_r2285997003)
        languageServerController.stop();
        if (enableLanguageServerProperty.getValue()) {
            remotePreferences.setEnableLanguageServer(true);
            languageServerController.start(messageHandler, remotePreferences.getLanguageServerPort());
        } else {
            remotePreferences.setEnableLanguageServer(false);
            languageServerController.stop();
        }

        trustStoreManager.flush();
    }

    public void clearLivePreview() {
        themeManager.clearLivePreview();
    }

    // This basically helps export the css file to disk.
    // it brings up a dialog box which helps you choose the path.
    public void exportCSSFile() {
        FileDialogConfiguration fileDialogConfiguration = new FileDialogConfiguration.Builder()
                .addExtensionFilter(StandardFileType.CSS)
                .withDefaultExtension(StandardFileType.CSS)
                .withInitialDirectory(preferences.getInternalPreferences().getLastPreferencesExportPath())
                .withInitialFileName("custom-theme.css")
                .build();

        dialogService.showFileSaveDialog(fileDialogConfiguration).ifPresent(file -> {
            try {
                editableTheme.writeToFile(file);
                dialogService.notify(Localization.lang("Exported theme to %0", file.getFileName().toString()));
            } catch (IOException e) {
                dialogService.showErrorDialogAndWait(Localization.lang("Could not export theme."), e);
            }
        });
    }

    public ValidationStatus fontSizeValidationStatus() {
        return fontSizeValidator.getValidationStatus();
    }

    public ValidationStatus themeValidationStatus() {
        return themeValidator.getValidationStatus();
    }

    public ValidationStatus themeColorSchemeValidationStatus() {
        return themeColorSchemeValidator.getValidationStatus();
    }

    @Override
    public boolean validateSettings() {
        CompositeValidator validator = new CompositeValidator();
        validator.addValidators(themeValidator, themeColorSchemeValidator);

        if (remoteServerProperty.getValue()) {
            validator.addValidators(remotePortValidator);
        }

        if (enableHttpServerProperty.getValue()) {
            validator.addValidators(httpPortValidator);
        }

        if (enableLanguageServerProperty.getValue()) {
            validator.addValidators(languageServerPortValidator);
        }

        if (fontOverrideProperty.getValue()) {
            validator.addValidators(fontSizeValidator);
        }

        ValidationStatus validationStatus = validator.getValidationStatus();
        if (!validationStatus.isValid()) {
            validationStatus.getHighestMessage().ifPresent(message ->
                    dialogService.showErrorDialogAndWait(message.getMessage()));
            return false;
        }
        return true;
    }

    @Override
    public List<String> getRestartWarnings() {
        return restartWarning;
    }

    public ReadOnlyListProperty<Language> languagesListProperty() {
        return this.languagesListProperty;
    }

    public ObjectProperty<Language> selectedLanguageProperty() {
        return this.selectedLanguageProperty;
    }

    /// Paired themes are named after the hue of the current color scheme, and the combo box re-reads the
    /// names of its entries when the item list changes. The selection is left alone: its own cell is
    /// refreshed by the view, so that the theme never passes through an invalid null in between.
    private void refreshThemeNames() {
        themesListProperty.setAll(ThemePreset.values());
    }

    public ReadOnlyListProperty<ThemePreset> themesListProperty() {
        return this.themesListProperty;
    }

    public ObjectProperty<ThemePreset> selectedThemeProperty() {
        return selectedThemeProperty;
    }

    public ReadOnlyListProperty<ThemeColorScheme> colorSchemeListProperty() {
        return colorSchemeListProperty;
    }

    public ObjectProperty<ThemeColorScheme> selectedThemeColorSchemeProperty() {
        return selectedThemeColorSchemeProperty;
    }

    public StringProperty customPathToThemeProperty() {
        return customPathToThemeProperty;
    }

    public BooleanProperty customThemeEnabledProperty() {
        return customThemeEnabled;
    }

    public void importCSSFile() {
        String fileDir = customPathToThemeProperty.getValue().isEmpty()
                         ? preferences.getInternalPreferences().getLastPreferencesExportPath().toString()
                         : customPathToThemeProperty.getValue();

        FileDialogConfiguration fileDialogConfiguration = new FileDialogConfiguration.Builder()
                .addExtensionFilter(StandardFileType.CSS)
                .withDefaultExtension(StandardFileType.CSS)
                .withInitialDirectory(fileDir)
                .build();

        dialogService.showFileOpenDialog(fileDialogConfiguration).ifPresent(file -> {
            customPathToThemeProperty.setValue(file.toAbsolutePath().toString());
            customThemeEnabled.set(true);
            checkImportedCssContrast(file);
        });
    }
    public void checkImportedCssContrast(Path cssPath) {
        try {
            String cssContent = Files.readString(cssPath);
            loadingEditorState = true;
            try {
                editableTheme.loadFromCss(cssContent);
            } finally {
                loadingEditorState = false;
                editorModified = false;
            }

            List<ThemeContrast.Failure> failures = ThemeContrast.findFailures(editableTheme);
            if (failures.isEmpty()) {
                dialogService.notify(Localization.lang(
                        "Imported CSS theme passed all contrast checks (≥ %.1f:1).",
                        ThemeContrast.MIN_RATIO));
            } else {
                String summary = failures.stream()
                                         .map(f -> "• %s on %s: %.2f:1 (minimum %.1f:1)".formatted(
                                                 f.pair().foregroundToken(),
                                                 f.pair().backgroundToken(),
                                                 f.ratio(),
                                                 ThemeContrast.MIN_RATIO))
                                         .collect(Collectors.joining("\n"));

                dialogService.showWarningDialogAndWait(
                        Localization.lang("Imported Theme Contrast Problems"),
                        Localization.lang("The imported CSS theme has %0 contrast problem(s):\n\n%1",
                                String.valueOf(failures.size()),
                                summary));
            }
        } catch (IOException e) {
            dialogService.showErrorDialogAndWait(Localization.lang("Could not read imported CSS theme."), e);
        }
    }


    public BooleanProperty fontOverrideProperty() {
        return fontOverrideProperty;
    }

    public StringProperty fontSizeProperty() {
        return fontSizeProperty;
    }

    public BooleanProperty openLastStartupProperty() {
        return openLastStartupProperty;
    }

    public BooleanProperty showAdvancedHintsProperty() {
        return this.showAdvancedHintsProperty;
    }

    public BooleanProperty confirmDeleteProperty() {
        return this.confirmDeleteProperty;
    }

    public BooleanProperty shouldAskForIncludingCrossReferences() {
        return this.shouldAskForIncludingCrossReferencesProperty;
    }

    public BooleanProperty confirmHideTabBarProperty() {
        return this.hideTabBarProperty;
    }

    public BooleanProperty donationNeverShowProperty() {
        return this.donationNeverShowProperty;
    }

    public ListProperty<BibDatabaseMode> biblatexModeListProperty() {
        return this.bibliographyModeListProperty;
    }

    public ObjectProperty<BibDatabaseMode> selectedBiblatexModeProperty() {
        return this.selectedBiblatexModeProperty;
    }

    public BooleanProperty alwaysReformatBibProperty() {
        return alwaysReformatBibProperty;
    }

    public BooleanProperty autosaveLocalLibrariesProperty() {
        return autosaveLocalLibraries;
    }

    public BooleanProperty createBackupProperty() {
        return this.createBackupProperty;
    }

    public StringProperty backupDirectoryProperty() {
        return this.backupDirectoryProperty;
    }

    public BooleanProperty usePostgresSearchProperty() {
        return this.usePostgresSearchProperty;
    }

    public void backupFileDirBrowse() {
        DirectoryDialogConfiguration dirDialogConfiguration =
                new DirectoryDialogConfiguration.Builder().withInitialDirectory(Path.of(backupDirectoryProperty().getValue())).build();
        dialogService.showDirectorySelectionDialog(dirDialogConfiguration)
                     .ifPresent(dir -> backupDirectoryProperty.setValue(dir.toString()));
    }

    public BooleanProperty remoteServerProperty() {
        return remoteServerProperty;
    }

    public StringProperty remotePortProperty() {
        return remotePortProperty;
    }

    public BooleanProperty enableHttpServerProperty() {
        return enableHttpServerProperty;
    }

    public StringProperty httpPortProperty() {
        return httpPortProperty;
    }

    public BooleanProperty directHttpImportProperty() {
        return remotePreferences.directHttpImportProperty();
    }

    public BooleanProperty enableLanguageServerProperty() {
        return enableLanguageServerProperty;
    }

    public StringProperty languageServerPortProperty() {
        return languageServerPortProperty;
    }

    public void openBrowser() {
        String url = "https://themes.jabref.org";
        try {
            NativeDesktop.openBrowser(url, preferences.getExternalApplicationsPreferences());
        } catch (IOException e) {
            dialogService.showErrorDialogAndWait(Localization.lang("Could not open website."), e);
        }
    }

    private Optional<Integer> getPortAsInt(String value) {
        try {
            return Optional.of(Integer.parseInt(value));
        } catch (NumberFormatException _) {
            return Optional.empty();
        }
    }
}
