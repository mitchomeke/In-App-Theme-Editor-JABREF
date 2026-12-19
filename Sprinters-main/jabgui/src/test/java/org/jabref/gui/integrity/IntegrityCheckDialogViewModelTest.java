package org.jabref.gui.integrity;

import java.util.List;
import java.util.Optional;

import org.jabref.gui.undo.HeadlessGuiUndoManager;
import org.jabref.logic.integrity.IntegrityMessage;
import org.jabref.logic.integrity.TitleChecker;
import org.jabref.model.entry.BibEntry;
import org.jabref.model.entry.field.StandardField;
import org.jabref.model.entry.types.StandardEntryType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests the "Protect capitals" fix of the integrity check dialog (US-06, US-08)
class IntegrityCheckDialogViewModelTest {

    private final HeadlessGuiUndoManager undoManager = new HeadlessGuiUndoManager();
    private BibEntry first;
    private BibEntry second;
    private BibEntry unbalanced;
    private IntegrityMessage firstMessage;
    private IntegrityMessage secondMessage;
    private IntegrityMessage unbalancedMessage;
    private IntegrityMessage otherMessage;
    private IntegrityCheckDialogViewModel viewModel;

    @BeforeEach
    void setUp() {
        first = new BibEntry(StandardEntryType.Article).withField(StandardField.TITLE, "A Study of DNA");
        second = new BibEntry(StandardEntryType.Article).withField(StandardField.TITLE, "Kraków and \\L\\'od\\'z");
        unbalanced = new BibEntry(StandardEntryType.Article).withField(StandardField.TITLE, "{A Study");
        firstMessage = unmaskedCapitals(first);
        secondMessage = unmaskedCapitals(second);
        unbalancedMessage = unmaskedCapitals(unbalanced);
        otherMessage = new IntegrityMessage("other problem", first, StandardField.TITLE);
        viewModel = new IntegrityCheckDialogViewModel(List.of(firstMessage, secondMessage, unbalancedMessage, otherMessage));
    }

    private static IntegrityMessage unmaskedCapitals(BibEntry entry) {
        return new IntegrityMessage(TitleChecker.getUnmaskedCapitalsMessage(), entry, StandardField.TITLE);
    }

    @Test
    void canProtectCapitalsOnlyForUnmaskedCapitalsWarning() {
        assertTrue(IntegrityCheckDialogViewModel.canProtectCapitals(firstMessage));
        assertFalse(IntegrityCheckDialogViewModel.canProtectCapitals(otherMessage));
        assertFalse(IntegrityCheckDialogViewModel.canProtectCapitals(
                new IntegrityMessage(TitleChecker.getUnmaskedCapitalsMessage(), first, StandardField.BOOKTITLE)));
    }

    // US-06 AC1, AC3: the fixed title passes the check and its message disappears
    @Test
    void protectCapitalsFixesTitleAndRemovesMessage() {
        IntegrityCheckDialogViewModel.ProtectCapitalsResult result = viewModel.protectCapitals(List.of(firstMessage), undoManager);

        assertEquals(Optional.of("{A} {S}tudy of {DNA}"), first.getField(StandardField.TITLE));
        assertEquals(List.of(firstMessage), result.fixedMessages());
        assertEquals(0, result.skippedCount());
        assertEquals(List.of(secondMessage, unbalancedMessage, otherMessage), viewModel.getMessages());
    }

    // US-06 AC2, AC4: all selected entries are fixed, and nothing else changes
    @Test
    void protectCapitalsChangesOnlySelectedEntries() {
        viewModel.protectCapitals(List.of(secondMessage), undoManager);

        assertEquals(Optional.of("{K}raków and {{\\L}}\\'od\\'z"), second.getField(StandardField.TITLE));
        assertEquals(Optional.of("A Study of DNA"), first.getField(StandardField.TITLE));
    }

    // Other messages in the selection are ignored, even for the same entry
    @Test
    void protectCapitalsIgnoresOtherMessages() {
        IntegrityCheckDialogViewModel.ProtectCapitalsResult result = viewModel.protectCapitals(List.of(otherMessage), undoManager);

        assertEquals(List.of(), result.fixedMessages());
        assertEquals(Optional.of("A Study of DNA"), first.getField(StandardField.TITLE));
        assertFalse(undoManager.canUndo());
    }

    // US-08 AC5: a title with unbalanced braces is skipped, reported and keeps its message
    @Test
    void protectCapitalsSkipsUnbalancedTitle() {
        IntegrityCheckDialogViewModel.ProtectCapitalsResult result = viewModel.protectCapitals(List.of(firstMessage, unbalancedMessage), undoManager);

        assertEquals(Optional.of("{A Study"), unbalanced.getField(StandardField.TITLE));
        assertEquals(1, result.skippedCount());
        assertEquals(List.of(firstMessage), result.fixedMessages());
        assertTrue(viewModel.getMessages().contains(unbalancedMessage));
    }

    // US-06 AC5: one undo reverts all changes of one run
    @Test
    void oneUndoRevertsWholeRun() {
        viewModel.protectCapitals(List.of(firstMessage, secondMessage), undoManager);

        undoManager.undo();

        assertEquals(Optional.of("A Study of DNA"), first.getField(StandardField.TITLE));
        assertEquals(Optional.of("Kraków and \\L\\'od\\'z"), second.getField(StandardField.TITLE));
        assertFalse(undoManager.canUndo());
    }
}
