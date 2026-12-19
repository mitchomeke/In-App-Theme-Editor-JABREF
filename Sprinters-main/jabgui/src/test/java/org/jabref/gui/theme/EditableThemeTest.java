package org.jabref.gui.theme;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import javafx.scene.paint.Color;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditableThemeTest {

    @Test
    void initializesWithLightDefaults() {
        EditableTheme theme = new EditableTheme();
        assertEquals(Color.web("F3F3F3"), theme.getColorOfToken("-color-bg-primary").get());
        assertEquals(Color.web("#FEFEFE"), theme.getColorOfToken("-color-bg-secondary").get());
        assertEquals(9, theme.getEditableColors().size());
    }

    @Test
    void loadDarkDefaultUpdatesTokens() {
        EditableTheme theme = new EditableTheme();
        theme.loadDarkDefaults();

        assertEquals(Color.web("000000"), theme.getColorOfToken("-color-bg-primary").get());
        assertEquals(Color.web("#272B38"), theme.getColorOfToken("-color-bg-secondary").get());
        assertEquals(9, theme.getEditableColors().size());
    }

    @Test
    void toCssOutputsValidRootBlockWithHexTokens() {
        EditableTheme theme = new EditableTheme();
        String css = theme.toCss();

        assertTrue(css.startsWith(".root {\n"));
        assertTrue(css.contains("    -color-bg-primary: #F3F3F3;\n"));
        assertTrue(css.contains("    -color-accent: #50618F;\n"));
        assertTrue(css.endsWith("}\n"));
    }

    @Test
    void listenerFiresOncePerEdit() {
        EditableTheme theme = new EditableTheme();
        AtomicInteger callCount = new AtomicInteger(0);
        theme.addListener(callCount::incrementAndGet);

        theme.loadDarkDefaults();
        assertEquals(1, callCount.get());

        theme.getColorOfToken("-color-accent").set(Color.web("#FF00AA"));
        assertEquals(2, callCount.get());
        assertTrue(theme.toCss().contains("    -color-accent: #FF00AA;\n"));
    }

    @Test
    void writeToFileAndLoadFromCssRoundTrip(@TempDir Path tempDir) throws IOException {
        // A new editable theme is created and set to the Dark Theme
        EditableTheme original = new EditableTheme();
        original.loadDarkDefaults();

        // We edit that said dark theme and change just one part of its colors.
        original.getColorOfToken("-color-accent").set(Color.web("#123456"));

        // we create a particular path for saving, and write the edited css to the path.
        Path cssFile = tempDir.resolve("exported-theme.css");
        original.writeToFile(cssFile);

        // then we try to load our edited css and check if its equal to the original.
        EditableTheme loaded = new EditableTheme();
        loaded.loadFromCss(Files.readString(cssFile));

        assertEquals(original.toCss(), loaded.toCss());
    }

    // we use this test to handle cases where the css files are corrupt or some tokens
    // and their colors are missing in the css file.
    @Test
    void loadFromCssFallsBackToLightDefaultsForMissingOrInvalidTokens() {
        // we create a new theme object and set it to the darkTheme.
        EditableTheme theme = new EditableTheme();
        theme.loadDarkDefaults();

        // We create a corrupted and invalid css file only holding 2 tokens instead of 9.
        String partialAndInvalidCss = """
                .root {
                    -color-accent: #112233;
                    -color-bg-primary: #ZZZZZZ;
                }
                """;

        // we try to set the theme objects tokens to that corrupted css file.
        theme.loadFromCss(partialAndInvalidCss);

        // Valid token from CSS is applied
        assertEquals(Color.web("#112233"), theme.getColorOfToken("-color-accent").get());
        // Malformed hex and omitted tokens fall back to Light defaults
        assertEquals(Color.web("#F3F3F3"), theme.getColorOfToken("-color-bg-primary").get());
        assertEquals(Color.web("#000000"), theme.getColorOfToken("-color-fg-default").get());
    }

    @Test
        // In the editable theme class we set that once all of the theme's tokens have been updated
        // we only fire listener's once, instead of for each token changed, this test validates that the number is truly 1.
    void loadFromCssNotifiesListenerOnlyOnce() {
        EditableTheme theme = new EditableTheme();
        AtomicInteger notificationCount = new AtomicInteger(0);
        theme.addListener(notificationCount::incrementAndGet);

        String fullCss = """
                .root {
                    -color-bg-primary: #101010;
                    -color-bg-secondary: #202020;
                    -color-bg-sidepane: #303030;
                    -color-fg-default: #F0F0F0;
                    -color-fg-muted: #A0A0A0;
                    -color-accent: #123456;
                    -color-accent-subtle: #654321;
                    -color-selection: #ABCDEF;
                    -color-border-light: #444444;
                }
                """;

        theme.loadFromCss(fullCss);

        assertEquals(1, notificationCount.get());
    }
}
