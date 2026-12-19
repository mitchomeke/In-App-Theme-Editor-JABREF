package org.jabref.gui.theme;

import java.util.Optional;

import javafx.scene.paint.Color;

public class Contrast {
    private static final double RED_WEIGHT = 0.2126;
    private static final double GREEN_WEIGHT = 0.7152;
    private static final double BLUE_WEIGHT = 0.0722;

    private static final double LINEAR_THRESHOLD = 0.03928;
    private static final double LINEAR_DIVISOR = 12.92;
    private static final double GAMMA_OFFSET = 0.055;
    private static final double GAMMA_DIVISOR = 1.055;
    private static final double GAMMA_EXPONENT = 2.4;

    private static final double LUMINANCE_OFFSET = 0.05;

    private static final double LIGHTNESS_STEP = 0.005;
    private static final double DEGREES_PER_SECTOR = 60.0;
    private static final int SECTOR_COUNT = 6;
    private static final double MAX_CHANNEL = 255.0;

    public static double linearize(double channel) {
        if (channel <= LINEAR_THRESHOLD) {
            return channel / LINEAR_DIVISOR;
        }
        return Math.pow((channel + GAMMA_OFFSET) / GAMMA_DIVISOR, GAMMA_EXPONENT);
    }

    public static double relativeLuminance(Color color) {
        return RED_WEIGHT * linearize(color.getRed()) + GREEN_WEIGHT * linearize(color.getGreen())
                + BLUE_WEIGHT * linearize(color.getBlue());
    }

    public static double contrastRatio(Color first, Color second) {
        double l1 = relativeLuminance(first);
        double l2 = relativeLuminance(second);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET);
    }

    public static double[] rgbToHSL(Color color) {
        double r = color.getRed();
        double g = color.getGreen();
        double b = color.getBlue();
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double lightness = (max + min) / 2;
        double hue = 0;
        double saturation = 0;
        double delta = max - min;

        if (delta != 0) { // delta == 0 means grey, so hue and saturation stay 0
            saturation = delta / (1 - Math.abs(2 * lightness - 1));
            if (max == r) {
                hue = ((g - b) / delta) % SECTOR_COUNT;
            } else if (max == g) {
                hue = (b - r) / delta + 2;
            } else {
                hue = (r - g) / delta + 4;
            }
            hue *= DEGREES_PER_SECTOR;
            if (hue < 0) {
                hue += DEGREES_PER_SECTOR * SECTOR_COUNT;
            }
        }
        return new double[] {hue, saturation, lightness};
    }

    public static Color hslToRGB(double hue, double saturation, double lightness) {
        double l = Math.max(0, Math.min(1, lightness)); // never go past black or white
        double chroma = (1 - Math.abs(2 * l - 1)) * saturation;
        double x = chroma * (1 - Math.abs((hue / DEGREES_PER_SECTOR) % 2 - 1));
        double m = l - chroma / 2;

        double r;
        double g;
        double b;
        switch ((int) (hue / DEGREES_PER_SECTOR) % SECTOR_COUNT) {
            case 0 -> {
                r = chroma;
                g = x;
                b = 0;
            }
            case 1 -> {
                r = x;
                g = chroma;
                b = 0;
            }
            case 2 -> {
                r = 0;
                g = chroma;
                b = x;
            }
            case 3 -> {
                r = 0;
                g = x;
                b = chroma;
            }
            case 4 -> {
                r = x;
                g = 0;
                b = chroma;
            }
            default -> {
                r = chroma;
                g = 0;
                b = x;
            }
        }
        return Color.rgb(
                (int) Math.round((r + m) * MAX_CHANNEL),
                (int) Math.round((g + m) * MAX_CHANNEL),
                (int) Math.round((b + m) * MAX_CHANNEL));
    }

    public static Optional<Color> suggestFix(Color foreground, Color background, double targetRatio) {
        if (contrastRatio(foreground, background) >= targetRatio) {
            return Optional.empty(); // already fine, nothing to suggest
        }

        double[] hsl = rgbToHSL(foreground);
        int maxSteps = (int) Math.round(1.0 / LIGHTNESS_STEP);

        for (int i = 1; i <= maxSteps; i++) {
            double offset = i * LIGHTNESS_STEP;
            Color darker = hsl[2] - offset >= 0 ? hslToRGB(hsl[0], hsl[1], hsl[2] - offset) : null;
            Color lighter = hsl[2] + offset <= 1 ? hslToRGB(hsl[0], hsl[1], hsl[2] + offset) : null;

            double darkerRatio = darker == null ? 0 : contrastRatio(darker, background);
            double lighterRatio = lighter == null ? 0 : contrastRatio(lighter, background);
            boolean darkerOk = darkerRatio >= targetRatio;
            boolean lighterOk = lighterRatio >= targetRatio;

            if (darkerOk && lighterOk) {
                return Optional.of(darkerRatio >= lighterRatio ? darker : lighter);
            }
            if (darkerOk) {
                return Optional.of(darker);
            }
            if (lighterOk) {
                return Optional.of(lighter);
            }
        }
        return Optional.empty();
    }
}
