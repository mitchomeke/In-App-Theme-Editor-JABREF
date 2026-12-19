package org.jabref.logic.formatter.casechanger;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.jabref.logic.integrity.TitleChecker;
import org.jabref.model.database.BibDatabaseContext;
import org.jabref.model.database.BibDatabaseMode;

import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Tests in addition to the general tests from [org.jabref.logic.formatter.FormatterTest]
@ResourceLock("Localization.lang")
class ProtectCapitalsFormatterTest {

    /// Titles with unbalanced braces or dollar signs, which the formatter leaves unchanged
    private static final List<String> UNBALANCED_TITLES = List.of(
            "{A Study",
            "A Study}",
            "The $x Case");

    /// Further real-world titles, so that the properties below are checked on more than 50 titles
    private static final List<String> MORE_TITLES = List.of(
            "Attention Is All You Need",
            "BERT: Pre-training of Deep Bidirectional Transformers for Language Understanding",
            "ImageNet Classification with Deep Convolutional Neural Networks",
            "A Survey on Large Language Models",
            "The Art of Computer Programming",
            "On the Electrodynamics of Moving Bodies",
            "Über die Grundlagen der Mathematik",
            "Étude des Systèmes Dynamiques",
            "Łódź and Kraków: A Comparison",
            "NP-Completeness of SAT",
            "Proof that $P \\neq NP$ is Hard",
            "Using \\textsc{Coq} for Verified Software",
            "The {GNU} Compiler Collection",
            "{IEEE} 802.11 Wireless Networks",
            "A Note on {\\'E}tienne's Theorem",
            "R\\'enyi Entropy and Shannon's Inequality",
            "macOS, iOS and watchOS Security",
            "TCP/IP Illustrated, Volume 1",
            "COVID-19: Lessons Learned",
            "Graph Neural Networks (GNNs) in Practice",
            "Why Johnny Can't Encrypt",
            "The \\TeX book",
            "Sorting in $O(n \\log n)$ Time",
            "Is It Safe? A Study of Rust's Borrow Checker",
            "#ACM# Computing Surveys",
            "deep learning");

    private final ProtectCapitalsFormatter formatter = new ProtectCapitalsFormatter();

    /// The examples of the bracing rules design (`SE20262027/Milestone3/automatic-bracing/Bracing-Rules-Design.md`), plus display maths
    private static Stream<Arguments> designExamples() {
        return Stream.of(
                // R1, R2: sequences of capitals, including the first letter
                Arguments.of("{A} {S}tudy of {DNA}", "A Study of DNA"),
                Arguments.of("{A}naliza {S}ystemów w {Ł}odzi", "Analiza Systemów w Łodzi"),
                Arguments.of("deep learning for graphs", "deep learning for graphs"),
                Arguments.of("{D}eep {L}earning: {A} {S}urvey", "Deep Learning: A Survey"),
                Arguments.of("{M}c{D}onald's {F}arm", "McDonald's Farm"),
                Arguments.of("i{P}hone {U}sage", "iPhone Usage"),
                Arguments.of("{COVID}-19 in {E}urope", "COVID-19 in Europe"),
                Arguments.of("{ǅ}emal {B}ijedić", "ǅemal Bijedić"),
                // R3: braced text is not changed
                Arguments.of("{ABC}", "{ABC}"),
                Arguments.of("{A} {DNA} {S}tudy", "A {DNA} Study"),
                Arguments.of("{The {DNA} Book}", "{The {DNA} Book}"),
                // R4: maths is wrapped as a whole if it contains a capital
                Arguments.of("{A}n {$O(N)$} {A}lgorithm", "An $O(N)$ Algorithm"),
                Arguments.of("{S}olving $x^2 + 1 = 0$ fast", "Solving $x^2 + 1 = 0$ fast"),
                Arguments.of("{$\\mathcal{O}(n)$} {B}ounds", "$\\mathcal{O}(n)$ Bounds"),
                Arguments.of("{$$X$$} test", "$$X$$ test"),
                // R5: commands are never split
                Arguments.of("{T}he {\\LaTeX}{} {C}ompanion", "The \\LaTeX{} Companion"),
                Arguments.of("\\textbf{Bold} claims", "\\textbf{Bold} claims"),
                Arguments.of("\\emph{rare} {E}vents", "\\emph{rare} Events"),
                Arguments.of("\\'{E}cole {N}ormale", "\\'Ecole Normale"),
                Arguments.of("\\\"{U}ber {G}raphs", "\\\"Uber Graphs"),
                Arguments.of("\\'{E}cole", "\\'{E}cole"),
                // R5: BibTeX lowercases the foreign letters \L, \O, \AA, \AE and \OE inside one pair of braces
                Arguments.of("{K}raków and {{\\L}}\\'od\\'z", "Kraków and \\L\\'od\\'z"),
                Arguments.of("{{\\O}}{}resund and {{\\AE}}{}gis", "\\O{}resund and \\AE{}gis"),
                // R6: escaped characters are ordinary text
                Arguments.of("{P}rices in \\$ and {E}uro", "Prices in \\$ and Euro"),
                Arguments.of("\\#{DNA}\\# {S}tudy", "\\#DNA\\# Study"),
                Arguments.of("\\{{DNA}\\} {S}tudy", "\\{DNA\\} Study"),
                // R7: string references are not changed
                Arguments.of("#IEEE# {T}ransactions", "#IEEE# Transactions"),
                // R7: every pair of unescaped # is a string reference, and a # without a partner is ordinary text
                Arguments.of("{P}ro {C}# 10 with .{NET} 6", "Pro C# 10 with .NET 6"),
                Arguments.of("{P}rogramming in {C}# and F#", "Programming in C# and F#"),
                Arguments.of("#{IEEE}\\# {T}ransactions", "#IEEE\\# Transactions"),
                // R1: capitals outside the Basic Multilingual Plane
                Arguments.of("{T}est {𝐀}bc", "Test 𝐀bc"),
                // R8: unbalanced braces or dollar signs leave the text unchanged
                Arguments.of("{A Study", "{A Study"),
                Arguments.of("A Study}", "A Study}"),
                Arguments.of("The $x Case", "The $x Case"),
                Arguments.of("", ""),
                // R10: an already protected title stays the same
                Arguments.of("{A} {S}tudy of {DNA}", "{A} {S}tudy of {DNA}"));
    }

    private static Stream<String> allTitles() {
        return Stream.concat(designExamples().map(arguments -> (String) arguments.get()[1]), MORE_TITLES.stream());
    }

    private static Stream<String> balancedTitles() {
        return allTitles().filter(title -> !UNBALANCED_TITLES.contains(title));
    }

    @ParameterizedTest
    @MethodSource("designExamples")
    void format(String expected, String input) {
        assertEquals(expected, formatter.format(input));
    }

    // R10
    @ParameterizedTest
    @MethodSource("allTitles")
    void formatIsIdempotent(String title) {
        String formatted = formatter.format(title);
        assertEquals(formatted, formatter.format(formatted));
    }

    // R9
    @ParameterizedTest
    @MethodSource("allTitles")
    void formatOnlyAddsBraces(String title) {
        assertEquals(withoutBraces(title), withoutBraces(formatter.format(title)));
    }

    // US-06: after the fix, the integrity check reports no unmasked capitals
    @ParameterizedTest
    @MethodSource("balancedTitles")
    void formattedTitlePassesTitleChecker(String title) {
        BibDatabaseContext databaseContext = new BibDatabaseContext();
        databaseContext.setMode(BibDatabaseMode.BIBTEX);
        TitleChecker checker = new TitleChecker(databaseContext);

        assertEquals(Optional.empty(), checker.checkValue(formatter.format(title)));
    }

    // R8: escaped braces and dollar signs are not counted, but a brace after an escaped backslash (`\\{`) is
    @ParameterizedTest
    @CsvSource(textBlock = """
            '',        true
            '{A} {B}', true
            '$x$ \\{', true
            '{A',      false
            '}A{',     false
            '$x',      false
            '\\\\{',   false
            """)
    void hasBalancedBracesAndDollars(String input, boolean expected) {
        assertEquals(expected, ProtectCapitalsFormatter.hasBalancedBracesAndDollars(input));
    }

    private static String withoutBraces(String text) {
        return text.replace("{", "").replace("}", "");
    }
}
