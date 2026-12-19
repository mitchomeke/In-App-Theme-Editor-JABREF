package org.jabref.gui.maintable.columns;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;

import org.jabref.gui.maintable.BibEntryTableViewModel;
import org.jabref.gui.maintable.MainTableColumnModel;
import org.jabref.logic.FilePreferences;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.pdf.PdfPageCountService;
import org.jabref.logic.util.StandardFileType;
import org.jabref.model.entry.LinkedFile;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/// Displays the estimated reading time of the first linked PDF.
@NullMarked
public class ReadingTimeColumn extends MainTableColumn<BibEntryTableViewModel> {

    private final PdfPageCountService pageCountService;
    private final DoubleProperty readingSpeed;
    private final FilePreferences filePreferences;
    private final Map<BibEntryTableViewModel, Integer> cachedPageCounts =
            new WeakHashMap<>();
    private final Map<BibEntryTableViewModel, Long> sortingRequests =
            new WeakHashMap<>();

    private long sortingRequestNumber = 0;
    private boolean sortRefreshScheduled;

    public ReadingTimeColumn(
            MainTableColumnModel model,
            PdfPageCountService pageCountService,
            FilePreferences filePreferences,
            DoubleProperty readingSpeed) {

        super(model);

        this.pageCountService = pageCountService;
        this.filePreferences = filePreferences;
        this.readingSpeed = readingSpeed;

        setText(Localization.lang("Reading Time"));
        setSortable(true);

        setComparator((first, second) -> {
            preloadPageCount(first);
            preloadPageCount(second);

            return compareForColumn(
                    cachedPageCounts.get(first),
                    cachedPageCounts.get(second),
                    getSortType() == SortType.DESCENDING
            );
        });

        setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue()));

        setCellFactory(_ -> new ReadingTimeCell());
    }

    private void scheduleSortRefresh() {
        if (sortRefreshScheduled) {
            return;
        }

        sortRefreshScheduled = true;

        Platform.runLater(() -> {
            sortRefreshScheduled = false;

            TableView<BibEntryTableViewModel> table = getTableView();

            if (table != null && table.getSortOrder().contains(this)) {
                table.sort();
            }
        });
    }

    private void cachePageCount(BibEntryTableViewModel entry, int count) {
        Integer previous = cachedPageCounts.put(entry, count);

        if (!Objects.equals(previous, count)) {
            scheduleSortRefresh();
        }
    }

    static <T> boolean needsPageCountLoad(
            T entry,
            Map<T, Integer> cached,
            Map<T, Long> requested) {

        return !cached.containsKey(entry)
                && !requested.containsKey(entry);
    }

    static <T> boolean isCurrentSortingRequest(
            T entry,
            long requestId,
            Map<T, Long> requested) {

        return Objects.equals(requestId, requested.get(entry));
    }

    private void preloadPageCount(BibEntryTableViewModel entry) {
        if (!needsPageCountLoad(entry, cachedPageCounts, sortingRequests)) {
            return;
        }

        findFirstPdf(entry).ifPresent(linkedFile ->
                linkedFile.findIn(
                        entry.getBibDatabaseContext(),
                        filePreferences
                ).ifPresent(path -> {
                    long requestId = ++sortingRequestNumber;
                    sortingRequests.put(entry, requestId);
                    pageCountService.getPageCountAsync(path)
                                    .exceptionally(_ -> Optional.empty())
                                    .thenAccept(result -> {
                                        Runnable update = () -> {
                                            // Ignore results from superseded requests.
                                            if (!isCurrentSortingRequest(entry, requestId, sortingRequests)) {
                                                return;
                                            }
                                            result.ifPresent(count ->
                                                    cachePageCount(entry, count));
                                        };
                                        Platform.runLater(update);
                                    });
                })
        );
    }

    static StringBinding createReadingTimeBinding(
            ObjectProperty<Integer> pageCount,
            DoubleProperty readingSpeed) {

        return Bindings.createStringBinding(
                () -> {
                    Integer count = pageCount.get();

                    if (count == null) {
                        return null;
                    }

                    return ReadingTimeFormatter.format(count, readingSpeed.get());
                },
                pageCount,
                readingSpeed
        );
    }

    static int compareForColumn(
            Integer first,
            Integer second,
            boolean descending) {

        if (first == null || second == null) {
            int result = comparePageCounts(first, second, true);
            return descending ? -result : result;
        }

        return Integer.compare(first, second);
    }

    private Optional<LinkedFile> findFirstPdf(BibEntryTableViewModel entry) {
        return entry.getLinkedFiles().getValue().stream()
                    .filter(file -> !file.isOnlineLink())
                    .filter(file -> StandardFileType.PDF.getName()
                                                        .equalsIgnoreCase(file.getFileType()))
                    .findFirst();
    }

    static int comparePageCounts(Integer first, Integer second, boolean ascending) {
        if (first == null && second == null) {
            return 0;
        }
        if (first == null) {
            return 1;
        }
        if (second == null) {
            return -1;
        }

        return ascending
               ? Integer.compare(first, second)
               : Integer.compare(second, first);
    }

    private class ReadingTimeCell
            extends TableCell<BibEntryTableViewModel, BibEntryTableViewModel> {

        private Optional<ObservableValue<List<LinkedFile>>> observedLinkedFiles =
                Optional.empty();

        private Optional<Path> lastPdfPath = Optional.empty();

        private long requestNumber;

        private final ChangeListener<List<LinkedFile>> linkedFilesListener =
                (_, _, _) -> {
                    lastPdfPath.ifPresent(pageCountService::invalidate);
                    lastPdfPath = Optional.empty();

                    if (getItem() != null) {
                        cachedPageCounts.remove(getItem());
                        sortingRequests.remove(getItem());
                        scheduleSortRefresh();
                    }

                    updateReadingTime();
                };

        private final ObjectProperty<Integer> pageCount =
                new SimpleObjectProperty<>();

        private ReadingTimeCell() {
            textProperty().bind(createReadingTimeBinding(pageCount, readingSpeed));
        }

        @Override
        protected void updateItem(
                @Nullable BibEntryTableViewModel entry,
                boolean empty) {

            super.updateItem(entry, empty);

            observedLinkedFiles.ifPresent(
                    files -> files.removeListener(linkedFilesListener));

            observedLinkedFiles = Optional.empty();

            requestNumber++;

            lastPdfPath = Optional.empty();
            pageCount.set(null);
            setTooltip(null);
            if (!empty && entry != null) {
                ObservableValue<List<LinkedFile>> linkedFiles =
                        entry.getLinkedFiles();

                observedLinkedFiles = Optional.of(linkedFiles);

                linkedFiles.addListener(linkedFilesListener);

                updateReadingTime();
            }
        }

        private void updateReadingTime() {
            Optional.ofNullable(getItem())
                    .ifPresent(this::updateReadingTime);
        }

        private void updateReadingTime(BibEntryTableViewModel entry) {
            long currentRequest = ++requestNumber;

            pageCount.set(null);
            setTooltip(null);

            findFirstPdf(entry).ifPresent(linkedFile ->

                    linkedFile.findIn(
                            entry.getBibDatabaseContext(),
                            filePreferences
                    ).ifPresentOrElse(

                            path -> requestPageCount(
                                    path, entry, currentRequest),

                            () -> showReadError(
                                    currentRequest, entry)
                    )
            );
        }

        private void requestPageCount(
                Path pdfPath,
                BibEntryTableViewModel entry,
                long currentRequest) {

            lastPdfPath = Optional.of(pdfPath);

            pageCountService.getPageCountAsync(pdfPath)
                            .exceptionally(_ -> Optional.empty())
                            .thenAccept(pageCountResult -> {

                                Runnable updateCell = () ->

                                        pageCountResult.ifPresentOrElse(

                                                count -> {
                                                    if (isCurrentRequest(currentRequest, entry)) {
                                                        cachePageCount(entry, count);
                                                        pageCount.set(count);
                                                        setTooltip(null);
                                                    }
                                                },

                                                () -> showReadError(
                                                        currentRequest, entry)
                                        );

                                if (Platform.isFxApplicationThread()) {
                                    updateCell.run();
                                } else {
                                    Platform.runLater(updateCell);
                                }
                            });
        }

        private void showReadError(
                long currentRequest,
                BibEntryTableViewModel entry) {
            if (isCurrentRequest(currentRequest, entry)) {
                pageCount.set(null);

                setTooltip(new Tooltip(
                        Localization.lang(
                                "The page count of the linked PDF could not be read."
                        )
                ));
            }
        }

        private boolean isCurrentRequest(
                long currentRequest,
                BibEntryTableViewModel entry) {
            return currentRequest == requestNumber
                    && !isEmpty()
                    && getItem() == entry;
        }
    }
}
