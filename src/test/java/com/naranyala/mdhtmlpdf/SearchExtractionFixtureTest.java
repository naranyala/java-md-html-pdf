package com.naranyala.mdhtmlpdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** End-to-end checks against checked-in source files and a real PDF file. */
class SearchExtractionFixtureTest {
    @TempDir Path tempDir;

    @Test
    void extractsAndValidatesCheckedInMarkdownFixture() throws IOException {
        String markdown = readFixture("search-fixture.md");
        SearchDocument result = DocumentContentExtractor.extract(markdown, DocumentFormat.MARKDOWN);

        assertNull(result.title());
        assertEquals(DocumentFormat.MARKDOWN, result.sourceFormat());
        assertEquals(List.of("heading:Search fixture",
                        "paragraph:This fixture verifies searchable Markdown extraction.",
                        "list_item:alpha token", "list_item:beta token"), summaries(result));
        assertTrue(result.normalizedText().contains("searchable markdown extraction"));
    }

    @Test
    void extractsAndValidatesCheckedInHtmlFixture() throws IOException {
        String html = readFixture("search-fixture.html");
        SearchDocument result = DocumentContentExtractor.extract(html, DocumentFormat.HTML);

        assertEquals("HTML Search Fixture", result.title());
        assertEquals("en", result.language());
        assertEquals("A known description for integration testing.", result.description());
        assertEquals(List.of(
                "heading:HTML fixture heading",
                "paragraph:Known body phrase for searching.",
                "paragraph:Follow the fixture guide.",
                "link:fixture guide",
                "list_item:First HTML item",
                "list_item:Second HTML item"), summaries(result));
        ContentBlock heading = result.blocks().get(0);
        assertEquals("fixture-heading", heading.attributes().get("id"));
        ContentBlock link = result.blocks().stream().filter(block -> block.type().equals("link")).findFirst().orElseThrow();
        assertEquals("https://example.test/guide", link.attributes().get("href"));
        assertFalse(result.plainText().contains("this secret"));
    }

    @Test
    void writesAndExtractsARealPdfFixtureFile() throws IOException {
        Path pdfFixture = tempDir.resolve("search-fixture.pdf");
        writePdfFixture(pdfFixture);
        assertTrue(Files.size(pdfFixture) > 0);

        SearchDocument result = DocumentContentExtractor.extract(pdfFixture, DocumentFormat.PDF);
        assertEquals(DocumentFormat.PDF, result.sourceFormat());
        assertEquals(List.of("pdf_line:PDF fixture searchable phrase", "pdf_line:Second PDF line"), summaries(result));
        assertTrue(result.blocks().stream().allMatch(block -> Integer.valueOf(1).equals(block.pageNumber())));
    }

    @Test
    void byteAndFileExtractionAgreeForCheckedInMarkdown() throws IOException {
        String markdown = readFixture("search-fixture.md");
        Path path = tempDir.resolve("copied-fixture.md");
        Files.writeString(path, markdown, StandardCharsets.UTF_8);

        SearchDocument fromBytes = DocumentContentExtractor.extract(markdown.getBytes(StandardCharsets.UTF_8), DocumentFormat.MARKDOWN);
        SearchDocument fromFile = DocumentContentExtractor.extract(path, DocumentFormat.MARKDOWN);
        assertEquals(summaries(fromBytes), summaries(fromFile));
        assertEquals(fromBytes.plainText(), fromFile.plainText());
    }

    private static String readFixture(String name) throws IOException {
        String resource = "/fixtures/" + name;
        try (InputStream input = SearchExtractionFixtureTest.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("Missing test fixture: " + resource);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> summaries(SearchDocument document) {
        return document.blocks().stream()
                .map(block -> block.type() + ":" + block.text())
                .collect(Collectors.toList());
    }

    private static void writePdfFixture(Path destination) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(PDType1Font.HELVETICA, 12);
                stream.newLineAtOffset(72, 720);
                stream.showText("PDF fixture searchable phrase");
                stream.newLineAtOffset(0, -18);
                stream.showText("Second PDF line");
                stream.endText();
            }
            document.save(destination.toFile());
        }
    }
}
