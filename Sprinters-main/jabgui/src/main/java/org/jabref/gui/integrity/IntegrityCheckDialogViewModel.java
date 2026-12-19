package org.jabref.gui.integrity;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import org.jabref.gui.AbstractViewModel;
import org.jabref.logic.formatter.casechanger.ProtectCapitalsFormatter;
import org.jabref.logic.integrity.IntegrityMessage;
import org.jabref.logic.integrity.TitleChecker;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.undo.UndoManager;
import org.jabref.model.entry.BibEntry;
import org.jabref.model.entry.field.StandardField;

public class IntegrityCheckDialogViewModel extends AbstractViewModel {

    private final ObservableList<IntegrityMessage> messages;
    private final ProtectCapitalsFormatter protectCapitalsFormatter = new ProtectCapitalsFormatter();

    public IntegrityCheckDialogViewModel(List<IntegrityMessage> messages) {
        this.messages = FXCollections.observableArrayList(messages);
    }

    public ObservableList<IntegrityMessage> getMessages() {
        return messages;
    }

    /// Whether the "Protect capitals" fix can be applied to this message
    public static boolean canProtectCapitals(IntegrityMessage message) {
        return (message.field() == StandardField.TITLE) && message.message().equals(TitleChecker.getUnmaskedCapitalsMessage());
    }

    /// Protects the capitals in the titles of the given messages as one undoable step (US-06).
    /// Messages that the fix does not apply to are ignored, so that only the chosen entries change.
    /// Fixed messages are removed from the list. A title that the formatter leaves unchanged,
    /// because its braces or dollar signs are unbalanced, is counted as skipped and keeps its message.
    public ProtectCapitalsResult protectCapitals(List<IntegrityMessage> selectedMessages, UndoManager undoManager) {
        List<IntegrityMessage> fixed = new ArrayList<>();
        List<IntegrityMessage> skipped = new ArrayList<>();
        undoManager.addEdit(Localization.lang("Protect capitals"), edit -> {
            for (IntegrityMessage message : selectedMessages) {
                if (!canProtectCapitals(message)) {
                    continue;
                }
                BibEntry entry = message.entry();
                String title = entry.getField(StandardField.TITLE).orElse("");
                String protectedTitle = protectCapitalsFormatter.format(title);
                if (protectedTitle.equals(title)) {
                    skipped.add(message);
                } else {
                    edit.addEdit(entry.setField(StandardField.TITLE, protectedTitle));
                    fixed.add(message);
                }
            }
        });
        messages.removeAll(fixed);
        return new ProtectCapitalsResult(fixed, skipped.size());
    }

    /// @param fixedMessages the messages whose entries were changed
    /// @param skippedCount  the number of entries left unchanged
    public record ProtectCapitalsResult(List<IntegrityMessage> fixedMessages, int skippedCount) {
    }
}
