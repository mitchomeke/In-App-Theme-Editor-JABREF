
package org.jabref.gui.maintable.columns;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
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
import org.jabref.logic.util.BackgroundTask;
import org.jabref.logic.util.DelayTaskThrottler;
import org.jabref.logic.util.TaskExecutor;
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

@NullMarked
class ReadingTimeColumnPerformanceTest extends JavaFxTest {

    private Optional<Stage> stage = Optional.empty();
    private Optional<TableView<BibEntryTableViewModel>> table = Optional.empty();
    private Optional<ReadingTimeColumn> readingTimeColumn = Optional.empty();

    @Override
    public void start(Stage stage) {
        this.stage = Optional.of(stage);
    }

    @Test
    void ignoresOldPageCountWhenPdfIsChangedBeforeTheAsyncResultArrives(
            @TempDir Path tempDir) throws Exception {

        Path firstPdf = createPdf(tempDir.resolve("first.pdf"), 1);
        Path secondPdf = createPdf(tempDir.resolve("second.pdf"), 3);

        BibEntry entry = entryWithPdf(firstPdf);
        QueuedTaskExecutor taskExecutor = new QueuedTaskExecutor();

        showEntries(List.of(entry), taskExecutor);

        assertEquals(1, taskExecutor.getPendingTaskCount());

        interact(() -> entry.setField(
                StandardField.FILE,
                FileFieldWriter.getStringRepresentation(
                        List.of(new LinkedFile("Second PDF", secondPdf, "PDF"))
                )
        ));

        awaitEvents();

        assertEquals(2, taskExecutor.getPendingTaskCount());

        // Complete the newer request first.
        taskExecutor.runTaskAt(1);
        awaitEvents();

        assertCellText(Localization.lang("%0 min", 12));

        // The older result must not overwrite the newer reading time.
        taskExecutor.runTaskAt(0);
        awaitEvents();

        assertCellText(Localization.lang("%0 min", 12));
    }

    @Test
    void displaysThousandEntryLibraryBeforePageCountsFinish(
            @TempDir Path tempDir) throws Exception {

        Path pdf = createPdf(tempDir.resolve("shared.pdf"), 2);

        List<BibEntry> entries = new ArrayList<>(1_000);

        for (int i = 0; i < 1_000; i++) {
            entries.add(entryWithPdf(pdf));
        }

        QueuedTaskExecutor taskExecutor = new QueuedTaskExecutor();

        showEntries(entries, taskExecutor);

        interact(() ->
                assertEquals(1_000, table.orElseThrow().getItems().size())
        );

        // All visible rows reference the same PDF, so the service should
        // schedule only one page-count operation.
        assertEquals(1, taskExecutor.getPendingTaskCount());

        // The table is already available although the page count is pending.
        assertCellText(null);

        taskExecutor.runTaskAt(0);
        awaitEvents();

        assertCellText(Localization.lang("%0 min", 8));
    }

    private static BibEntry entryWithPdf(Path pdfPath) {
        return new BibEntry().withField(
                StandardField.FILE,
                FileFieldWriter.getStringRepresentation(
                        List.of(new LinkedFile("Paper", pdfPath, "PDF"))
                )
        );
    }

    private static Path createPdf(Path pdfPath, int numberOfPages)
            throws IOException {

        try (PDDocument document = new PDDocument()) {
            for (int i = 0; i < numberOfPages; i++) {
                document.addPage(new PDPage());
            }

            document.save(pdfPath.toFile());
        }

        return pdfPath;
    }

    private void showEntries(List<BibEntry> entries, TaskExecutor taskExecutor) {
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
                                                             .map(entry -> new BibEntryTableViewModel(
                                                                     entry, databaseContext, formatter
                                                             ))
                                                             .toList();

            TableView<BibEntryTableViewModel> entryTable =
                    new TableView<>(FXCollections.observableArrayList(viewModels));

            ReadingTimeColumn column = new ReadingTimeColumn(
                    new MainTableColumnModel(MainTableColumnModel.Type.READING_TIME),
                    new PdfPageCountService(taskExecutor),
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
        interact(() ->
                assertEquals(expectedText, getReadingTimeCell().getText())
        );
    }

    private TableCell<?, ?> getReadingTimeCell() {
        return table.orElseThrow().lookupAll(".table-cell").stream()
                    .filter(TableCell.class::isInstance)
                    .map(node -> (TableCell<?, ?>) node)
                    .filter(cell ->
                            cell.getTableColumn() == readingTimeColumn.orElseThrow()
                    )
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("Reading Time table cell was not created")
                    );
    }

    private static final class QueuedTaskExecutor implements TaskExecutor {

        private final List<PendingTask<?>> pendingTasks = new ArrayList<>();

        @Override
        public <V> Future<V> execute(BackgroundTask<V> task) {
            CompletableFuture<V> future = new CompletableFuture<>();
            pendingTasks.add(new PendingTask<>(task, future));
            return future;
        }

        private int getPendingTaskCount() {
            return pendingTasks.size();
        }

        private void runTaskAt(int index) throws Exception {
            executeTask(pendingTasks.remove(index));
        }

        private static <V> void executeTask(PendingTask<V> pendingTask)
                throws Exception {

            try {
                V result = pendingTask.task().call();

                Consumer<V> onSuccess = pendingTask.task().getOnSuccess();

                if (onSuccess != null && !pendingTask.task().isCancelled()) {
                    onSuccess.accept(result);
                }

                pendingTask.future().complete(result);
            } catch (Exception exception) {
                Consumer<Exception> onException =
                        pendingTask.task().getOnException();

                if (onException != null) {
                    onException.accept(exception);
                }

                pendingTask.future().completeExceptionally(exception);
                throw exception;
            }
        }

        @Override
        public <V> Future<?> schedule(
                BackgroundTask<V> task,
                long delay,
                TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void shutdown() {
        }

        @Override
        public DelayTaskThrottler createThrottler(int delay) {
            throw new UnsupportedOperationException();
        }

        private record PendingTask<V>(
                BackgroundTask<V> task,
                CompletableFuture<V> future) {
        }
    }
}
