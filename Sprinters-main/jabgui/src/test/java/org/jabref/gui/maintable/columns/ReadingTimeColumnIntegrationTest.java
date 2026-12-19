package org.jabref.gui.maintable.columns;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;

import org.jabref.gui.maintable.BibEntryTableViewModel;
import org.jabref.gui.maintable.MainTableColumnModel;
import org.jabref.gui.maintable.MainTableFieldValueFormatter;
import org.jabref.gui.maintable.NameDisplayPreferences;
import org.jabref.gui.testutils.JavaFxTest;
import org.jabref.logic.FilePreferences;
import org.jabref.logic.bibtex.FileFieldWriter;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.pdf.PdfPageCountService;
import org.jabref.logic.util.CurrentThreadTaskExecutor;
import org.jabref.model.database.BibDatabaseContext;
import org.jabref.model.entry.BibEntry;
import org.jabref.model.entry.LinkedFile;
import org.jabref.model.entry.field.StandardField;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@NullMarked
public class ReadingTimeColumnIntegrationTest extends JavaFxTest {

    private Optional<Stage> stage = Optional.empty();
    private Optional<TableView<BibEntryTableViewModel>> table = Optional.empty();
    private Optional<ReadingTimeColumn> readingTimeColumn = Optional.empty();

    @Override
    public void start(Stage stage) {
        this.stage = Optional.of(stage);
    }

    @Test
    void displaysReadingTimeForFirstLocalPdfAndIgnoresOnlineAndNonPdfFiles(@TempDir Path tempDir) throws IOException {
        Path firstPdf = createPdf(tempDir.resolve("first.pdf"), 2);
        Path secondPdf = createPdf(tempDir.resolve("second.pdf"), 8);

        Path textFile = java.nio.file.Files.createFile(tempDir.resolve("notes.txt"));

        BibEntry entry = entryWithFiles(List.of(
                new LinkedFile("Online PDF", "https://example.org/online.pdf", "PDF"),
                new LinkedFile("Notes", textFile, "TXT"),
                new LinkedFile("First PDF", firstPdf, "PDF"),
                new LinkedFile("Second PDF", secondPdf, "PDF")
        ));

        showEntries(List.of(entry), new PdfPageCountService(new CurrentThreadTaskExecutor()));

        assertCellText(Localization.lang("%0 min", 8));
    }

    @Test
    void leavesCellEmptyWhenEntryHasNoLinkedPdf(@TempDir Path tempDir) throws IOException {
        Path textFile = Files.createFile(tempDir.resolve("notes.txt"));

        BibEntry entry = entryWithFiles(List.of(
                new LinkedFile("Online PDF", "https://example.org/paper.pdf", "PDF"),
                new LinkedFile("Notes", textFile, "TXT")
        ));

        showEntries(List.of(entry), new PdfPageCountService(new CurrentThreadTaskExecutor()));

        assertCellText(null);
        assertCellHasNoTooltip();
    }

    @Test
    void showsTooltipWhenLinkedPdfDoesNotExist(@TempDir Path tempDir) {
        Path missingPdf = tempDir.resolve("missing.pdf");

        BibEntry entry = entryWithFiles(List.of(
                new LinkedFile("Missing PDF", missingPdf, "PDF")
        ));

        showEntries(List.of(entry), new PdfPageCountService(new CurrentThreadTaskExecutor()));

        assertCellText(null);
        assertCellTooltip(Localization.lang(
                "The page count of the linked PDF could not be read."
        ));
    }

    @Test
    void showsTooltipWhenLinkedPdfIsCorrupted(@TempDir Path tempDir) throws IOException {
        Path corruptedPdf = tempDir.resolve("corrupted.pdf");
        Files.writeString(corruptedPdf, "This is not a PDF file");

        BibEntry entry = entryWithFiles(List.of(
                new LinkedFile("Corrupted PDF", corruptedPdf, "PDF")
        ));

        showEntries(List.of(entry), new PdfPageCountService(new CurrentThreadTaskExecutor()));

        assertCellText(null);
        assertCellTooltip(Localization.lang(
                "The page count of the linked PDF could not be read."
        ));
    }

    private static BibEntry entryWithFiles(List<LinkedFile> linkedFiles) {
        return new BibEntry().withField(
                StandardField.FILE,
                FileFieldWriter.getStringRepresentation(linkedFiles)
        );
    }

    @Test
    void updatesReadingTimeWhenLinkedPdfChanges(@TempDir Path tempDir) throws IOException {
        Path firstPdf = createPdf(tempDir.resolve("first.pdf"), 1);
        Path secondPdf = createPdf(tempDir.resolve("second.pdf"), 3);

        BibEntry entry = entryWithFiles(List.of(
                new LinkedFile("First PDF", firstPdf, "PDF")
        ));

        showEntries(List.of(entry), new PdfPageCountService(new CurrentThreadTaskExecutor()));

        assertCellText(Localization.lang("%0 min", 4));

        interact(() -> entry.setField(
                StandardField.FILE,
                FileFieldWriter.getStringRepresentation(
                        new LinkedFile("Second PDF", secondPdf, "PDF")
                )
        ));

        awaitEvents();

        assertCellText(Localization.lang("%0 min", 12));
    }

    private static Path createPdf(Path path, int pageCount) throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (int i = 0; i < pageCount; i++) {
                document.addPage(new PDPage());
            }

            document.save(path.toFile());
        }

        return path;
    }

    private void showEntries(List<BibEntry> entries, PdfPageCountService pageCountService) {
        interact(() -> {
            BibDatabaseContext databaseContext = new BibDatabaseContext();

            SimpleObjectProperty<MainTableFieldValueFormatter> formatter =
                    new SimpleObjectProperty<>(
                            new MainTableFieldValueFormatter(
                                    NameDisplayPreferences.getDefault(),
                                    databaseContext
                            )
                    );

            List<BibEntryTableViewModel> viewModels = entries.stream()
                                                             .map(entry -> new BibEntryTableViewModel(entry, databaseContext, formatter))
                                                             .toList();

            TableView<BibEntryTableViewModel> entryTable =
                    new TableView<>(FXCollections.observableArrayList(viewModels));

            ReadingTimeColumn column = new ReadingTimeColumn(
                    new MainTableColumnModel(MainTableColumnModel.Type.READING_TIME),
                    pageCountService,
                    FilePreferences.getDefault(),
                    new SimpleDoubleProperty(4.0)
            );

            entryTable.getColumns().add(column);
            entryTable.setFixedCellSize(28);

            table = Optional.of(entryTable);
            readingTimeColumn = Optional.of(column);

            Stage currentStage = stage.orElseThrow();
            currentStage.setScene(new Scene(entryTable, 500, 250));
            currentStage.show();

            entryTable.applyCss();
            entryTable.layout();
        });

        awaitEvents();
    }

    private void assertCellText(@Nullable String expectedText) {
        interact(() -> assertEquals(expectedText, getReadingTimeCell().getText()));
    }

    private void assertCellHasNoTooltip() {
        interact(() -> assertNull(getReadingTimeCell().getTooltip()));
    }

    private void assertCellTooltip(String expectedText) {
        interact(() -> {
            Tooltip tooltip = Optional.ofNullable(getReadingTimeCell().getTooltip())
                                      .orElseThrow();

            assertEquals(expectedText, tooltip.getText());
        });
    }

    private TableCell<?, ?> getReadingTimeCell() {
        TableView<BibEntryTableViewModel> entryTable = table.orElseThrow();
        ReadingTimeColumn column = readingTimeColumn.orElseThrow();

        return entryTable.lookupAll(".table-cell").stream()
                         .filter(TableCell.class::isInstance)
                         .map(node -> (TableCell<?, ?>) node)
                         .filter(cell -> cell.getTableColumn() == column)
                         .findFirst()
                         .orElseThrow(() ->
                                 new AssertionError("Reading Time table cell was not created")
                         );
    }
}
