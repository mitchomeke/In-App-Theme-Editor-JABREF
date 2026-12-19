package org.jabref.logic.pdf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.jabref.logic.util.CurrentThreadTaskExecutor;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@NullMarked
class PdfPageCountServiceTest {

    @Test
    void readsPageCountFromPdf(@TempDir Path tempDir) throws IOException {
        Path pdfPath = createPdf(tempDir.resolve("test.pdf"), 3);
        PdfPageCountService service = new PdfPageCountService(new CurrentThreadTaskExecutor());

        assertEquals(Optional.of(3), service.getPageCountAsync(pdfPath).join());
    }

    @Test
    void returnsEmptyForMissingPdf(@TempDir Path tempDir) {
        PdfPageCountService service = new PdfPageCountService(new CurrentThreadTaskExecutor());

        assertEquals(Optional.empty(),
                service.getPageCountAsync(tempDir.resolve("missing.pdf")).join());
    }

    @Test
    void returnsEmptyForCorruptedPdf(@TempDir Path tempDir) throws IOException {
        Path pdfPath = tempDir.resolve("corrupted.pdf");
        Files.writeString(pdfPath, "This is not a valid PDF");

        PdfPageCountService service = new PdfPageCountService(new CurrentThreadTaskExecutor());

        assertEquals(Optional.empty(), service.getPageCountAsync(pdfPath).join());
    }

    @Test
    void cachesPageCountForRepeatedRequests(@TempDir Path tempDir) throws IOException {
        Path pdfPath = createPdf(tempDir.resolve("test.pdf"), 2);
        PdfPageCountService service = new PdfPageCountService(new CurrentThreadTaskExecutor());

        CompletableFuture<Optional<Integer>> firstRequest =
                service.getPageCountAsync(pdfPath);

        CompletableFuture<Optional<Integer>> secondRequest =
                service.getPageCountAsync(pdfPath);

        assertSame(firstRequest, secondRequest);
        assertEquals(Optional.of(2), firstRequest.join());
    }

    @Test
    void invalidatesCachedPageCount(@TempDir Path tempDir) throws IOException {
        Path pdfPath = createPdf(tempDir.resolve("test.pdf"), 1);
        PdfPageCountService service = new PdfPageCountService(new CurrentThreadTaskExecutor());

        assertEquals(Optional.of(1), service.getPageCountAsync(pdfPath).join());

        service.invalidate(pdfPath);

        Files.delete(pdfPath);
        createPdf(pdfPath, 4);

        assertEquals(Optional.of(4), service.getPageCountAsync(pdfPath).join());
    }

    @Test
    void returnsEmptyForEncryptedPdf(@TempDir Path tempDir) throws IOException {
        Path pdfPath = tempDir.resolve("encrypted.pdf");

        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());

            StandardProtectionPolicy protectionPolicy =
                    new StandardProtectionPolicy(
                            "owner-password",
                            "user-password",
                            new AccessPermission()
                    );

            protectionPolicy.setEncryptionKeyLength(128);
            document.protect(protectionPolicy);
            document.save(pdfPath.toFile());
        }

        PdfPageCountService service =
                new PdfPageCountService(new CurrentThreadTaskExecutor());

        assertEquals(Optional.empty(), service.getPageCountAsync(pdfPath).join());
    }

    private static Path createPdf(Path pdfPath, int numberOfPages) throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (int i = 0; i < numberOfPages; i++) {
                document.addPage(new PDPage());
            }

            document.save(pdfPath.toFile());
        }

        return pdfPath;
    }
}
