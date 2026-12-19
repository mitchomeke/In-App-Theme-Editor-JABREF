package org.jabref.gui.theme;

import java.util.List;

import javafx.scene.paint.Color;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeContrastTest {

    @Test
    void lightDefaultsHaveNoFailures() {
        EditableTheme theme = new EditableTheme();

        List<ThemeContrast.Failure> failures = ThemeContrast.findFailures(theme);

        assertTrue(failures.isEmpty());
    }

    @Test
    void lowContrastMutedTextFailsAgainstAllThreeBackgrounds() {
        EditableTheme theme = new EditableTheme();
        theme.getColorOfToken("-color-fg-muted").set(Color.web("#CCCCCC"));

        List<ThemeContrast.Failure> failures = ThemeContrast.findFailures(theme);

        assertEquals(3, failures.size());
        for (ThemeContrast.Failure failure : failures) {
            assertEquals("-color-fg-muted", failure.pair().foregroundToken());
            assertTrue(failure.ratio() < ThemeContrast.MIN_RATIO);
        }
    }

    @Test
    void blackBackgroundFailsOnlyPairsThatUseIt() {
        EditableTheme theme = new EditableTheme();
        theme.getColorOfToken("-color-bg-primary").set(Color.BLACK);

        List<ThemeContrast.Failure> failures = ThemeContrast.findFailures(theme);

        assertEquals(2, failures.size());
        for (ThemeContrast.Failure failure : failures) {
            assertEquals("-color-bg-primary", failure.pair().backgroundToken());
        }
    }

    @Test
    void suggestFixResolvesFailingPair() {
        EditableTheme theme = new EditableTheme();
        theme.getColorOfToken("-color-fg-muted").set(Color.web("#CCCCCC"));

        ThemeContrast.Failure firstFailure = ThemeContrast.findFailures(theme).getFirst();
        Color suggested = ThemeContrast.suggestFix(theme, firstFailure.pair()).orElseThrow();
        theme.getColorOfToken("-color-fg-muted").set(suggested);

        assertTrue(Contrast.contrastRatio(
                suggested,
                theme.getColorOfToken(firstFailure.pair().backgroundToken()).get()) >= ThemeContrast.MIN_RATIO);
    }

    @Test
    void suggestFixReturnsEmptyWhenPairAlreadyPasses() {
        EditableTheme theme = new EditableTheme();
        ThemeContrast.ContrastPair passingPair = new ThemeContrast.ContrastPair("-color-fg-default", "-color-bg-primary");

        assertTrue(ThemeContrast.suggestFix(theme, passingPair).isEmpty());
    }
}
