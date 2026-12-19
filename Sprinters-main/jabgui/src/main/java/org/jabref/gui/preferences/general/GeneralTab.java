package org.jabref.gui.preferences.general;

import java.util.List;
import java.util.regex.Pattern;

import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Callback;
import javafx.util.converter.IntegerStringConverter;

import org.jabref.gui.StateManager;
import org.jabref.gui.preferences.AbstractPreferenceTabView;
import org.jabref.gui.theme.ThemeColorScheme;
import org.jabref.gui.theme.ThemeContrast;
import org.jabref.gui.theme.ThemeManager;
import org.jabref.gui.theme.ThemePreset;
import org.jabref.gui.theme.ThemePreviewView;
import org.jabref.gui.util.URLs;
import org.jabref.gui.util.ViewModelListCellFactory;
import org.jabref.http.manager.HttpServerManager;
import org.jabref.languageserver.controller.LanguageServerController;
import org.jabref.logic.UiMessageHandler;
import org.jabref.logic.help.HelpFile;
import org.jabref.logic.l10n.Language;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.remote.server.RemoteListenerServerManager;
import org.jabref.model.database.BibDatabaseMode;

import com.airhacks.afterburner.injection.Injector;

public class GeneralTab extends AbstractPreferenceTabView<GeneralTabViewModel> {

    // Formats the font-size input so that only integers can be entered.
    private final TextFormatter<Integer> fontSizeFormatter = new TextFormatter<>(new IntegerStringConverter(), 9,
            change -> {
                if (Pattern.matches("\\d*", change.getText())) {
                    return change;
                }
                change.setText("0");
                return change;
            });

    public GeneralTab() {
        this.viewModel = new GeneralTabViewModel(
                dialogService,
                preferences,
                Injector.instantiateModelOrService(HttpServerManager.class),
                Injector.instantiateModelOrService(LanguageServerController.class),
                Injector.instantiateModelOrService(UiMessageHandler.class),
                Injector.instantiateModelOrService(RemoteListenerServerManager.class),
                Injector.instantiateModelOrService(StateManager.class),
                Injector.instantiateModelOrService(ThemeManager.class)
        );
        buildView();
    }

    @Override
    public String getTabName() {
        return Localization.lang("General");
    }

    private void buildView() {
        Node content = form()

                .section(Localization.lang("Appearance"), appearance -> appearance
                                .searchableCombo(Localization.lang("Language"),
                                        viewModel.languagesListProperty(),
                                        viewModel.selectedLanguageProperty(),
                                        Language::getDisplayName)
                                .combo(Localization.lang("Color scheme"),
                                        viewModel.colorSchemeListProperty(),
                                        viewModel.selectedThemeColorSchemeProperty(),
                                        ThemeColorScheme::getLocalizedName,
                                        colorScheme -> colorScheme.validate(viewModel.themeColorSchemeValidationStatus()))
                                .combo(Localization.lang("Theme"),
                                        viewModel.themesListProperty(),
                                        viewModel.selectedThemeProperty(),
                                        themeName(),
                                        theme -> {
                                            theme.validate(viewModel.themeValidationStatus());
                                            refreshThemeNameOnColorSchemeChange(theme.getNode());
                                        })
                                .field(Localization.lang("Preview"), buildThemePreview())
                                .checkWithField(Localization.lang("Custom theme"), viewModel.customThemeEnabledProperty(), viewModel.customPathToThemeProperty(),
                                        path -> path
                                                .browse(viewModel::importCSSFile)
                                                .disableWhen(viewModel.customThemeEnabledProperty().not())
                                                .grow())
                                .hyperlink(Localization.lang("Get more themes..."), viewModel::openBrowser)
                                .checkbox(Localization.lang("Override default font settings"), viewModel.fontOverrideProperty())
                                .field(Localization.lang("Size"), buildFontSizeSpinner(),
                                        size -> size.validate(viewModel.fontSizeValidationStatus())),
                        appearance -> appearance.help(URLs.CUSTOM_THEME_DOC))
                .section(Localization.lang("Theme editor"), editor -> editor
                        .buttonRow(
                                // these are buttons placed side by side in order to change the themes to default themes.
                                createPresetButton(Localization.lang("Start from Light"), viewModel::LoadLightThemeDefaults),
                                createPresetButton(Localization.lang("Start from Dark"), viewModel::LoadDarkThemeDefaults),
                                createPresetButton(Localization.lang("Export CSS..."), viewModel::exportCSSFile))
                        .field(Localization.lang("Primary background"), buildColorPickerWithWarning("-color-bg-primary"))
                        .field(Localization.lang("Secondary background"), buildColorPickerWithWarning("-color-bg-secondary"))
                        .field(Localization.lang("Sidepane background"), buildColorPickerWithWarning("-color-bg-sidepane"))
                        .field(Localization.lang("Default text"), buildColorPickerWithWarning("-color-fg-default"))
                        .field(Localization.lang("Muted text"), buildColorPickerWithWarning("-color-fg-muted"))
                        .field(Localization.lang("Accent"), buildColorPicker("-color-accent"))
                        .field(Localization.lang("Subtle accent"), buildColorPicker("-color-accent-subtle"))
                        .field(Localization.lang("Selection"), buildColorPicker("-color-selection"))
                        .field(Localization.lang("Light border"), buildColorPicker("-color-border-light")))

                .section(Localization.lang("User interface"), userInterface -> userInterface
                        .checkbox(Localization.lang("Open last edited libraries on startup"), viewModel.openLastStartupProperty())
                        .checkbox(Localization.lang("Show advanced hints (i.e. helpful tooltips, suggestions and explanation)"), viewModel.showAdvancedHintsProperty())
                        .checkbox(Localization.lang("Show confirmation dialog when deleting entries"), viewModel.confirmDeleteProperty())
                        .checkbox(Localization.lang("Ask whether to include cross-references when copying to another library"), viewModel.shouldAskForIncludingCrossReferences())
                        .checkbox(Localization.lang("Hide tab bar when single library is present"), viewModel.confirmHideTabBarProperty())
                        .checkbox(Localization.lang("Do not show donation prompt again"), viewModel.donationNeverShowProperty())
                        .checkbox(Localization.lang("Experimental search (Postgres)"), viewModel.usePostgresSearchProperty()))

                .section(Localization.lang("Single instance"), singleInstance -> singleInstance
                        .checkWithField(Localization.lang("Enforce single JabRef instance (and allow remote operations) using port"),
                                viewModel.remoteServerProperty(), viewModel.remotePortProperty(),
                                port -> port.validate(viewModel.remotePortValidationStatus())
                                            .help(HelpFile.REMOTE)))

                .section(Localization.lang("HTTP Server"), httpServer -> httpServer
                        .checkWithField(Localization.lang("Enable HTTP Server (e.g., for JabMap) on port"),
                                viewModel.enableHttpServerProperty(), viewModel.httpPortProperty(),
                                port -> port.validate(viewModel.httpPortValidationStatus()))
                        .checkbox(Localization.lang("Skip import dialog for entries received from browser extensions"), viewModel.directHttpImportProperty()))

                .section(Localization.lang("LSP Server"), lspServer -> lspServer
                        .checkWithField(Localization.lang("Enable LSP Server on port"),
                                viewModel.enableLanguageServerProperty(), viewModel.languageServerPortProperty(),
                                port -> port.validate(viewModel.languageServerPortValidationStatus())))

                .section(Localization.lang("Libraries"), libraries -> libraries
                        .combo(Localization.lang("Default library mode"),
                                viewModel.biblatexModeListProperty(), viewModel.selectedBiblatexModeProperty(), BibDatabaseMode::getFormattedName))

                .section(Localization.lang("Saving"), saving -> saving
                        .checkbox(Localization.lang("Always reformat library on save and export"), viewModel.alwaysReformatBibProperty())
                        .checkbox(Localization.lang("Autosave local libraries"), viewModel.autosaveLocalLibrariesProperty(),
                                autosave -> autosave.help(HelpFile.AUTOSAVE))
                        .checkWithField(Localization.lang("Create backup"), viewModel.createBackupProperty(),
                                viewModel.backupDirectoryProperty(),
                                directory -> directory
                                        .grow()
                                        .browse(viewModel::backupFileDirBrowse)))

                .build();

        // when javafx attaches the content to the scene, the newScene becomes non null.
        content.sceneProperty().addListener((_, _, newScene) -> {
            if (newScene != null) {
                // when javaFx attaches the newScene to the window, the newWindow becomes non null.
                newScene.windowProperty().addListener((_, _, newWindow) -> {
                    if (newWindow != null) {
                        newWindow.showingProperty().addListener((_, _, isShowing) -> {
                            // if the dialog box isnt showing anymore because it has been closed or something
                            // we remove the current live preview cause we're showing nothing.
                            if (!isShowing) {
                                viewModel.clearLivePreview();
                            }
                        });
                    }
                });
            }
        });

        setContent(content);
    }

    private ColorPicker buildColorPicker(String tokenName) {
        ColorPicker picker = new ColorPicker();
        picker.valueProperty().bindBidirectional(viewModel.getEditableTheme().getColorOfToken(tokenName));
        return picker;
    }

    /// A color picker with a warning label beside it. The label is visible only while this token
    /// is part of a failing contrast pair; its tooltip lists each failing pair and its ratio.
    private Node buildColorPickerWithWarning(String tokenName) {
        ColorPicker picker = buildColorPicker(tokenName);

        Label warning = new Label("⚠ " + Localization.lang("Low contrast"));
        warning.getStyleClass().add("warning");
        Tooltip tooltip = new Tooltip();
        warning.setTooltip(tooltip);
        Button fixButton = new Button(Localization.lang("Suggest fix"));
        fixButton.setOnAction(_ -> viewModel.applySuggestedFixForToken(tokenName));

        Runnable update = () -> {
            List<String> details = viewModel.getContrastFailures().stream()
                                            .filter(f -> f.pair().foregroundToken().equals(tokenName)
                                                    || f.pair().backgroundToken().equals(tokenName))
                                            .map(f -> Localization.lang("%0 on %1: %2:1 (minimum %3:1)",
                                                    tokenLabel(f.pair().foregroundToken()),
                                                    tokenLabel(f.pair().backgroundToken()),
                                                    String.format("%.1f", f.ratio()),
                                                    String.valueOf(ThemeContrast.MIN_RATIO)))
                                            .toList();
            boolean failing = !details.isEmpty();
            warning.setVisible(failing);
            warning.setManaged(failing);
            boolean canFix = viewModel.getContrastFailures().stream()
                                      .anyMatch(f -> f.pair().foregroundToken().equals(tokenName));
            fixButton.setVisible(canFix);
            fixButton.setManaged(canFix);
            tooltip.setText(String.join("\n", details));
        };
        viewModel.getContrastFailures()
                 .addListener((ListChangeListener<ThemeContrast.Failure>) _ -> update.run());
        update.run();

        HBox box = new HBox(8, picker, warning, fixButton);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static String tokenLabel(String token) {
        return switch (token) {
            case "-color-bg-primary" ->
                    Localization.lang("Primary background");
            case "-color-bg-secondary" ->
                    Localization.lang("Secondary background");
            case "-color-bg-sidepane" ->
                    Localization.lang("Sidepane background");
            case "-color-fg-default" ->
                    Localization.lang("Default text");
            case "-color-fg-muted" ->
                    Localization.lang("Muted text");
            default ->
                    token;
        };
    }

    // Creates a particular button for the default theme presets, when its clicked, action.run() is done.
    private Button createPresetButton(String label, Runnable action) {
        Button button = new Button(label);
        button.setOnAction(_ -> action.run());
        return button;
    }

    /// Themes that pair a dark and a light hue are named after the hue of the selected color scheme.
    private Callback<ThemePreset, String> themeName() {
        return theme -> theme.getLocalizedName(viewModel.selectedThemeColorSchemeProperty().get());
    }

    /// A [ComboBox] renders its button cell -- the collapsed row showing the selection -- only when that
    /// cell's item changes. Names that follow the color scheme therefore need a fresh cell; the entries in
    /// the popup are re-rendered by the view model refreshing the item list.
    private void refreshThemeNameOnColorSchemeChange(ComboBox<ThemePreset> themes) {
        viewModel.selectedThemeColorSchemeProperty().addListener(_ -> themes.setButtonCell(
                new ViewModelListCellFactory<ThemePreset>()
                        .withText(themeName())
                        .call(null)));
    }

    private ThemePreviewView buildThemePreview() {
        ThemePreviewView preview = new ThemePreviewView();
        preview.bind(viewModel.selectedThemeProperty(), viewModel.selectedThemeColorSchemeProperty());
        return preview;
    }

    private Spinner<Integer> buildFontSizeSpinner() {
        Spinner<Integer> fontSize = new Spinner<>();
        fontSize.setValueFactory(GeneralTabViewModel.fontSizeValueFactory);
        fontSize.setEditable(true);
        fontSize.setMaxWidth(100.0);
        fontSize.getEditor().setAlignment(Pos.CENTER_RIGHT);
        fontSize.getEditor().textProperty().bindBidirectional(viewModel.fontSizeProperty());
        fontSize.getEditor().setTextFormatter(fontSizeFormatter);
        fontSize.disableProperty().bind(viewModel.fontOverrideProperty().not());
        return fontSize;
    }
}
