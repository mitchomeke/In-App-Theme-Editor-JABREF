package org.jabref.gui.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.scene.paint.Color;

public class ThemeContrast {
    public static final double MIN_RATIO = 4.5;

    public record ContrastPair(String foregroundToken, String backgroundToken) {
    }

    public record Failure(ContrastPair pair, double ratio) {
    }

    public static final List<ContrastPair> PAIRS = List.of(
            new ContrastPair("-color-fg-default", "-color-bg-primary"),
            new ContrastPair("-color-fg-default", "-color-bg-secondary"),
            new ContrastPair("-color-fg-default", "-color-bg-sidepane"),
            new ContrastPair("-color-fg-muted", "-color-bg-primary"),
            new ContrastPair("-color-fg-muted", "-color-bg-secondary"),
            new ContrastPair("-color-fg-muted", "-color-bg-sidepane"));

    public static List<Failure> findFailures(EditableTheme theme) {
        List<Failure> failures = new ArrayList<>();
        for (ContrastPair pair : PAIRS) {
            Color fg = theme.getColorOfToken(pair.foregroundToken()).get();
            Color bg = theme.getColorOfToken(pair.backgroundToken()).get();
            if (fg == null || bg == null) {
                continue;
            }
            double ratio = Contrast.contrastRatio(fg, bg);
            if (ratio < MIN_RATIO) {
                failures.add(new Failure(pair, ratio));
            }
        }
        return failures;
    }

    public static Optional<Color> suggestFix(EditableTheme theme, ContrastPair pair) {
        Color fg = theme.getColorOfToken(pair.foregroundToken()).get();
        Color bg = theme.getColorOfToken(pair.backgroundToken()).get();
        if (fg == null || bg == null) {
            return Optional.empty();
        }
        return Contrast.suggestFix(fg, bg, MIN_RATIO);
    }
}
