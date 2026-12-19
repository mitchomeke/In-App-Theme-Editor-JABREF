package org.jabref.gui.theme;

import javafx.scene.paint.Color;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ContrastTest {
    private static final double DELTA = 0.01;

    @Test
    public void blackOnWhiteIs21To1() {
        assertEquals(21.0, Contrast.contrastRatio(Color.BLACK, Color.WHITE), DELTA);
    }

    @Test
    public void whiteOnWhiteIs1To1() {
        assertEquals(1.0, Contrast.contrastRatio(Color.WHITE, Color.WHITE), DELTA);
    }

    @Test
    public void blackOnBlackIs1To1() {
        assertEquals(1.0, Contrast.contrastRatio(Color.BLACK, Color.BLACK), DELTA);
    }

    @Test
    public void ratioDoesNotDependOnArgumentOrder() {
        assertEquals(
                Contrast.contrastRatio(Color.BLACK, Color.WHITE),
                Contrast.contrastRatio(Color.WHITE, Color.BLACK),
                DELTA);
    }

    @Test
    public void luminanceOfWhiteIs1() {
        assertEquals(1.0, Contrast.relativeLuminance(Color.WHITE), DELTA);
    }

    @Test
    public void luminanceOfBlackIs0() {
        assertEquals(0.0, Contrast.relativeLuminance(Color.BLACK), DELTA);
    }

    @Test
    public void luminanceOfPureRedIsTheRedWeight() {
        assertEquals(0.2126, Contrast.relativeLuminance(Color.RED), 0.0001);
    }

    @Test
    public void greyOnWhiteJustPassesAA() {
        assertEquals(4.54, Contrast.contrastRatio(Color.web("#767676"), Color.WHITE), DELTA);
    }

    @Test
    public void linearizeUsesStraightLineForDarkValues() {
        assertEquals(0.02 / 12.92, Contrast.linearize(0.02), 0.0001);
    }

    @Test
    public void suggestFixReturnsPassingColour() {
        Color fg = Color.web("#777777");
        Color bg = Color.WHITE;
        Color fixed = Contrast.suggestFix(fg, bg, 4.5).orElseThrow();
        assertTrue(Contrast.contrastRatio(fixed, bg) >= 4.5);
    }

    @Test
    public void suggestFixReturnsEmptyWhenAlreadyPassing() {
        assertTrue(Contrast.suggestFix(Color.BLACK, Color.WHITE, 4.5).isEmpty());
    }

    @Test
    public void suggestFixKeepsHueAndSaturation() {
        Color fg = Color.web("#5a8fd6");
        Color fixed = Contrast.suggestFix(fg, Color.WHITE, 4.5).orElseThrow();
        double[] before = Contrast.rgbToHSL(fg);
        double[] after = Contrast.rgbToHSL(fixed);
        assertEquals(before[0], after[0], 2.0);   // hue, in degrees
        assertEquals(before[1], after[1], 0.03);  // saturation
    }

    @Test
    public void suggestFixLightensOnDarkBackground() {
        Color fixed = Contrast.suggestFix(Color.web("#333333"), Color.BLACK, 4.5).orElseThrow();
        assertTrue(Contrast.rgbToHSL(fixed)[2] > Contrast.rgbToHSL(Color.web("#333333"))[2]);
    }

    @Test
    public void hslConversionOfKnownBlue() {
        Color blue = Color.web("#5a8fd6");
        double[] hsl = Contrast.rgbToHSL(blue);
        assertEquals(214.0, hsl[0], 1.0);  // hue in degrees
        assertEquals(0.60, hsl[1], 0.01);  // saturation
        assertEquals(0.60, hsl[2], 0.01);  // lightness
    }

    @Test
    public void hslRoundTripKeepsColour() {
        Color original = Color.web("#5a8fd6");
        double[] hsl = Contrast.rgbToHSL(original);
        Color back = Contrast.hslToRGB(hsl[0], hsl[1], hsl[2]);
        assertEquals(original.getRed(), back.getRed(), 0.01);
        assertEquals(original.getGreen(), back.getGreen(), 0.01);
        assertEquals(original.getBlue(), back.getBlue(), 0.01);
    }
}
