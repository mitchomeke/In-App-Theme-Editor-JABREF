package org.jabref.gui.theme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.paint.Color;

public class EditableTheme {
    // This helps to scan the string for patterns like -color-accent:#FFFF and updates the matching Object Color Properties.
    private static final Pattern TOKEN_PATTERN = Pattern.compile("(-color-[a-z-]+)\\s*:\\s*(#[0-9a-fA-F]{6,8})\\s*;");

    // This map contains the editable color tokens in the particular css file / theme.
    // Whether it be the background, surfaces...
    Map<String, ObjectProperty<Color>> editableColors = new LinkedHashMap<>();

    // A list of all the listener objects watching the class for updates
    // After any updates, they run their operation
    private final List<Runnable> listeners = new ArrayList<>();

    // A boolean created in order not to notify unnecessarily.
    private boolean suppressNotifications;

    // We're initializing the colors with the Light theme, so that at start up, its a faithful copy of
    // the light theme
    public EditableTheme() {
        suppressNotifications = false;
        registerTokens(
                "-color-bg-primary",
                "-color-bg-secondary",
                "-color-bg-sidepane",
                "-color-fg-default",
                "-color-fg-muted",
                "-color-accent",
                "-color-accent-subtle",
                "-color-selection",
                "-color-border-light"
        );
        loadLightDefaults();
    }

    // Assigning a particular color token to its default color.
    private void registerTokens(String... tokenNames) {
        for (String tokenName : tokenNames) {
            ObjectProperty<Color> property = new SimpleObjectProperty<>();

            // every javaFx objects lets you add a listener after a change has occurred.
            // obs is a reference to the property that just got changed,
            // old color is the previous value stored before the change occurred.
            // new color is the value after the change occurred.
            property.addListener((obs, oldColor, newColor) -> {
                if (!suppressNotifications) {
                    notifyListeners();
                }
            });
            editableColors.put(tokenName, property);
        }
    }

    // Sets the new color for the particular token, only changes the color, token stays same.
    private void setColor(String tokenName, String hexColor) {
        ObjectProperty<Color> property = editableColors.get(tokenName);
        if (property != null) {
            property.set(Color.web(hexColor));
        }
    }

    // getting the color of a particular token.
    public ObjectProperty<Color> getColorOfToken(String tokenName) {
        return editableColors.get(tokenName);
    }

    public Map<String, ObjectProperty<Color>> getEditableColors() {
        return Collections.unmodifiableMap(editableColors);
    }

    // we are surpressing the notifications here so that onChange doesn't fire 9 times unnecessarily.
    // so we only fire once at the end when all colors are set.
    public void loadLightDefaults() {
        suppressNotifications = true;
        try {
            setColor("-color-bg-primary", "#F3F3F3");
            setColor("-color-bg-secondary", "#FEFEFE");
            setColor("-color-bg-sidepane", "#DDDDDD");
            setColor("-color-fg-default", "#000000");
            setColor("-color-fg-muted", "#404040");
            setColor("-color-accent", "#50618F");
            setColor("-color-accent-subtle", "#A3B7E6");
            setColor("-color-selection", "#A3B7E6");
            setColor("-color-border-light", "#DDDDDD");
        } finally {
            suppressNotifications = false;
        }
        notifyListeners();
    }

    // we are surpressing the notifications here so that onChange doesn't fire 9 times unnecessarily.
    // so we only fire once at the end when all colors are set.
    public void loadDarkDefaults() {
        suppressNotifications = true;
        try {
            setColor("-color-bg-primary", "#000000");
            setColor("-color-bg-secondary", "#272B38");
            setColor("-color-bg-sidepane", "#212330");
            setColor("-color-fg-default", "#E5E7EA");
            setColor("-color-fg-muted", "#7D8591");
            setColor("-color-accent", "#2C9490");
            setColor("-color-accent-subtle", "#255652");
            setColor("-color-selection", "#255652");
            setColor("-color-border-light", "#424758");
        } finally {
            suppressNotifications = false;
        }
        notifyListeners();
    }

    public void addListener(Runnable onChange) {
        listeners.add(onChange);
    }

    private void notifyListeners() {
        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    // This is used by the Theme Manager to turn each object of the editable colors into a css file
    // In order to preview and save.
    public String toCss() {
        StringBuilder css = new StringBuilder(".root {\n");
        for (Map.Entry<String, ObjectProperty<Color>> entry : editableColors.entrySet()) {
            Color color = entry.getValue().get();
            if (color != null) {
                css.append("    ")
                   .append(entry.getKey())
                   .append(": ")
                   .append(toHex(color))
                   .append(";\n");
            }
        }
        css.append("}\n");
        return css.toString();
    }

    private static String toHex(Color color) {
        int r = (int) Math.round(color.getRed() * 255);
        int g = (int) Math.round(color.getGreen() * 255);
        int b = (int) Math.round(color.getBlue() * 255);
        return String.format("#%02X%02X%02X", r, g, b);
    }

    /// Loads token values from a CSS string (e.g., a saved or exported custom theme file),
    /// falling back to Light defaults for any tokens not present in the CSS.
    public void loadFromCss(String cssContent) {
        // turning of the notifications to the listeners until we're done loading the file.
        suppressNotifications = true;

        // setting the theme to a light theme as a safe fallback because who knows if the css file is corrupt or
        // if the user imported or edited a css file that has only 2 or 1 token overriden.
        try {
            setColor("-color-bg-primary", "#F3F3F3");
            setColor("-color-bg-secondary", "#FEFEFE");
            setColor("-color-bg-sidepane", "#DDDDDD");
            setColor("-color-fg-default", "#000000");
            setColor("-color-fg-muted", "#404040");
            setColor("-color-accent", "#50618F");
            setColor("-color-accent-subtle", "#A3B7E6");
            setColor("-color-selection", "#A3B7E6");
            setColor("-color-border-light", "#DDDDDD");

            // if the css file exists.
            if (cssContent != null) {
                // we get the tokens and its colors using the pattern matcher.
                Matcher matcher = TOKEN_PATTERN.matcher(cssContent);
                // for every token and its color, we split them.
                while (matcher.find()) {
                    String token = matcher.group(1);
                    String hex = matcher.group(2);

                    // if the token if one of our editable colors, we set the color
                    // or else, we just ignore that said token.
                    if (editableColors.containsKey(token)) {
                        try {
                            setColor(token, hex);
                        } catch (IllegalArgumentException ignored) {
                            // Keep default if hex value is malformed
                        }
                    }
                }
            }
        } finally {
            // we turn on notifications and finally notify our listeners about the changes in our file.
            suppressNotifications = false;
        }
        notifyListeners();
    }

    // this method basically writes the current editable theme to the particular target folder.
    public void writeToFile(Path target) throws IOException {
        // if the path doesnt have a parent, we create one.
        // this stops us from getting a no file found exception.
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        // this function writes the current custom theme to the target, calling toCss which
        // creates our css file using the current tokens and colors.
        Files.writeString(target, toCss(), StandardCharsets.UTF_8);
    }
}
