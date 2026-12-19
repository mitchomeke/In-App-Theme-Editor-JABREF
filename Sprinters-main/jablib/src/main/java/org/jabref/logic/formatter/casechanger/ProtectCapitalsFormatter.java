package org.jabref.logic.formatter.casechanger;

import java.util.Set;

import org.jabref.logic.bibtex.FieldWriter;
import org.jabref.logic.formatter.Formatter;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.util.strings.StringUtil;

import org.jspecify.annotations.NullMarked;

/// Adds {} brackets around every capital letter, so that BibTeX styles keep the case.
/// Unlike [ProtectTermsFormatter], it needs no term list.
/// Text with unbalanced braces or dollar signs is returned unchanged.
/// Related formatter: [UnprotectTermsFormatter]
@NullMarked
public class ProtectCapitalsFormatter extends Formatter {

    /// Commands for capital letters that BibTeX lowercases even inside `{\L}`, so they get a second pair of braces
    private static final Set<String> FOREIGN_LETTER_COMMANDS = Set.of("\\AA", "\\AE", "\\L", "\\O", "\\OE");

    @Override
    public String getName() {
        return Localization.lang("Protect capitals");
    }

    @Override
    public String getKey() {
        return "protect_capitals";
    }

    @Override
    public String format(String value) {
        if (!hasBalancedBracesAndDollars(value)) {
            return value;
        }
        return putBracesAroundCapitals(value);
    }

    @Override
    public String getDescription() {
        return Localization.lang("Adds {} brackets around all capital letters to preserve their case.");
    }

    @Override
    public String getExampleInput() {
        return "A Study of DNA";
    }

    /// Wraps capital letters in curly braces, so that BibTeX keeps their case.
    ///
    /// - Each sequence of capital letters (Unicode uppercase or titlecase) gets one pair of braces: `McDonald` becomes `{M}c{D}onald`.
    /// - Text that is already inside braces is not changed.
    /// - Maths (`$...$` or `$$...$$`) is not changed inside. If it contains a capital, the whole segment is braced: `{$O(N)$}`.
    /// - A LaTeX command is never split. A command whose name contains a capital is braced as a whole (`{\LaTeX}`),
    ///   and a capital after an accent command is braced on its own (`\'{E}`), because BibTeX still changes the case inside `{\'E}`.
    ///   The foreign letters `\AA`, `\AE`, `\L`, `\O` and `\OE` get two pairs of braces (`{{\L}}`), because BibTeX lowercases them inside `{\L}`.
    /// - Escaped characters (`\{`, `\}`, `\$`, `\#`) are ordinary text.
    /// - BibTeX string references (`#name#`) are not changed. Like [FieldWriter], every pair of unescaped `#` is a reference, so `C# and F#` leaves ` and F` alone.
    ///   A `#` without a closing partner is ordinary text. [org.jabref.logic.integrity.BibStringChecker] warns about both cases.
    ///
    /// The input should have balanced braces and dollar signs, see [#hasBalancedBracesAndDollars(String)].
    ///
    /// @param s The string to modify.
    /// @return The resulting string after wrapping capitals.
    private static String putBracesAroundCapitals(String s) {
        StringBuilder buf = new StringBuilder();
        int depth = 0;
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            boolean atTopLevel = depth == 0;
            int stringReferenceEnd = atTopLevel ? findStringReferenceEnd(s, i) : -1;
            if (c == '\\') {
                i = appendCommand(s, i, atTopLevel, buf);
            } else if (stringReferenceEnd >= 0) {
                buf.append(s, i, stringReferenceEnd);
                i = stringReferenceEnd;
            } else if (atTopLevel && (c == '$')) {
                i = appendMath(s, i, buf);
            } else if (atTopLevel && isCapital(s.codePointAt(i))) {
                i = appendCapitals(s, i, buf);
            } else {
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                }
                buf.append(c);
                i++;
            }
        }
        return buf.toString();
    }

    /// Checks that the unescaped braces are balanced and that the number of unescaped dollar signs is even.
    /// The formatter cannot tell where a missing brace or dollar sign belongs, so callers skip such text.
    public static boolean hasBalancedBracesAndDollars(String s) {
        int depth = 0;
        int dollars = 0;
        for (int i = 0; i < s.length(); i++) {
            if (FieldWriter.isEscaped(s, i)) {
                continue;
            }
            char c = s.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth < 0) {
                    return false;
                }
            } else if (c == '$') {
                dollars++;
            }
        }
        return (depth == 0) && (dollars % 2 == 0);
    }

    /// Appends the LaTeX command starting at `start` (a backslash) and returns the index after it.
    private static int appendCommand(String s, int start, boolean canBrace, StringBuilder buf) {
        int end = start + 1;
        while ((end < s.length()) && isAsciiLetter(s.charAt(end))) {
            end++;
        }
        if (end > start + 1) {
            String command = s.substring(start, end);
            if (canBrace && FOREIGN_LETTER_COMMANDS.contains(command)) {
                buf.append("{{").append(command).append("}}");
            } else if (canBrace && command.codePoints().anyMatch(ProtectCapitalsFormatter::isCapital)) {
                buf.append('{').append(command).append('}');
            } else {
                buf.append(command);
            }
            return end;
        }

        end = Math.min(start + 2, s.length());
        buf.append(s, start, end);
        boolean isAccent = (end == start + 2) && (StringUtil.SPECIAL_COMMAND_CHARS.indexOf(s.charAt(start + 1)) >= 0);
        if (canBrace && isAccent) {
            return appendCapitals(s, end, buf);
        }
        return end;
    }

    /// Appends the maths segment starting at `start` (a dollar sign) and returns the index after it.
    private static int appendMath(String s, int start, StringBuilder buf) {
        String delimiter = s.startsWith("$$", start) ? "$$" : "$";
        int end = start + delimiter.length();
        while ((end < s.length()) && !s.startsWith(delimiter, end)) {
            // Skip the escaped character, so that `\$` does not close the segment
            end += (s.charAt(end) == '\\') ? 2 : 1;
        }
        end = Math.min(end + delimiter.length(), s.length());
        String math = s.substring(start, end);
        if (math.codePoints().anyMatch(ProtectCapitalsFormatter::isCapital)) {
            buf.append('{').append(math).append('}');
        } else {
            buf.append(math);
        }
        return end;
    }

    /// Appends the capitals starting at `start` wrapped in one pair of braces and returns the index after them.
    /// Appends nothing if there is no capital at `start`.
    private static int appendCapitals(String s, int start, StringBuilder buf) {
        int end = start;
        // Code points, not chars, so that capitals outside the Basic Multilingual Plane (such as `𝐀`) are found too
        while ((end < s.length()) && isCapital(s.codePointAt(end))) {
            end += Character.charCount(s.codePointAt(end));
        }
        if (end > start) {
            buf.append('{').append(s, start, end).append('}');
        }
        return end;
    }

    /// Returns the index after the string reference (`#...#`) starting at `start`, or -1 if there is none.
    /// A reference runs to the next unescaped `#`, the same rule as in [org.jabref.logic.integrity.TitleChecker].
    private static int findStringReferenceEnd(String s, int start) {
        if (s.charAt(start) != FieldWriter.BIBTEX_STRING_START_END_SYMBOL) {
            return -1;
        }
        int end = start + 1;
        while (end < s.length()) {
            char c = s.charAt(end);
            if (c == FieldWriter.BIBTEX_STRING_START_END_SYMBOL) {
                return end + 1;
            }
            // Skip the escaped character, so that `\#` does not close the reference
            end += (c == '\\') ? 2 : 1;
        }
        return -1;
    }

    /// Uses the same letter categories as [org.jabref.logic.integrity.TitleChecker].
    private static boolean isCapital(int codePoint) {
        int type = Character.getType(codePoint);
        return (type == Character.UPPERCASE_LETTER) || (type == Character.TITLECASE_LETTER);
    }

    private static boolean isAsciiLetter(char c) {
        return ((c >= 'a') && (c <= 'z')) || ((c >= 'A') && (c <= 'Z'));
    }
}
