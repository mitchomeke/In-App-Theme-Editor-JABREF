
package org.jabref.logic.pdf;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.jabref.logic.util.BackgroundTask;
import org.jabref.logic.util.TaskExecutor;

import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/// Reads PDF page counts asynchronously and caches the results.
@NullMarked
public class PdfPageCountService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PdfPageCountService.class);

    private final TaskExecutor taskExecutor;

    private final ConcurrentMap<Path, CompletableFuture<Optional<Integer>>> pageCountCache =
            new ConcurrentHashMap<>();

    public PdfPageCountService(TaskExecutor taskExecutor) {
        this.taskExecutor = taskExecutor;
    }

    /// Returns the number of pages in a PDF without blocking the calling thread.
    ///
    /// The PDF path must already be resolved to a local file.
    public CompletableFuture<Optional<Integer>> getPageCountAsync(Path pdfPath) {
        Path normalizedPath = pdfPath.toAbsolutePath().normalize();

        return pageCountCache.computeIfAbsent(
                normalizedPath,
                this::loadPageCountAsync
        );
    }

    private CompletableFuture<Optional<Integer>> loadPageCountAsync(Path pdfPath) {
        CompletableFuture<Optional<Integer>> result = new CompletableFuture<>();

        try {
            BackgroundTask.wrap(() -> readPageCount(pdfPath))
                          .onSuccess(result::complete)
                          .onFailure(exception -> {
                              LOGGER.debug("Could not read page count from PDF {}", pdfPath, exception);
                              result.complete(Optional.empty());
                          })
                          .executeWith(taskExecutor);
        } catch (RuntimeException exception) {
            LOGGER.debug("Could not schedule PDF page counting for {}", pdfPath, exception);
            result.complete(Optional.empty());
        }

        return result;
    }

    private Optional<Integer> readPageCount(Path pdfPath) {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            return Optional.of(document.getNumberOfPages());
        } catch (IOException | RuntimeException exception) {
            LOGGER.debug("Could not read page count from PDF {}", pdfPath, exception);
            return Optional.empty();
        }
    }

    /// Removes the cached page count for a particular PDF.
    public void invalidate(Path pdfPath) {
        Path normalizedPath = pdfPath.toAbsolutePath().normalize();
        pageCountCache.remove(normalizedPath);
    }

    /// Removes all cached page counts.
    public void clearCache() {
        pageCountCache.clear();
    }
}
