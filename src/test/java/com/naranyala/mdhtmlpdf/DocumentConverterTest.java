package com.naranyala.mdhtmlpdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DocumentConverterTest {
    @Test void markdownCoversHeadingsEmphasisListsAndCode() {
        String markdown = "# H1\n\n## H2\n\n- one\n- two\n\n**bold** *italic* `code`\n\n```java\nint x = 1;\n```";
        String html = DocumentConverter.markdownToHtml(markdown);
        assertAll(
            () -> assertTrue(html.contains("<h1>H1</h1>")),
            () -> assertTrue(html.contains("<h2>H2</h2>")),
            () -> assertTrue(html.contains("<li>one</li>")),
            () -> assertTrue(html.contains("<strong>bold</strong>")),
            () -> assertTrue(html.contains("<em>italic</em>")),
            () -> assertTrue(html.contains("<code>code</code>")),
            () -> assertTrue(html.contains("<code class=\"language-java\">"))
        );
    }

    @Test void markdownEmptyAndSpecialCharactersAreSafe() {
        assertEquals("", DocumentConverter.markdownToHtml(""));
        String html = DocumentConverter.markdownToHtml("& < > `&amp;`");
        assertTrue(html.contains("&amp;"));
        assertTrue(html.contains("&lt;"));
        assertTrue(html.contains("&gt;"));
    }

    @Test void htmlToMarkdownCoversStructure() {
        String md = DocumentConverter.htmlToMarkdown("<h1>Hello</h1><p><strong>world</strong></p><ul><li>one</li><li>two</li></ul><a href=\"https://example.com\">link</a>");
        assertAll(
            () -> assertTrue(md.contains("# Hello")),
            () -> assertTrue(md.contains("**world**")),
            () -> assertTrue(md.contains("* one") || md.contains("- one") || md.contains("*   one")),
            () -> assertTrue(md.contains("[link](https://example.com)"))
        );
    }

    @Test void htmlFragmentAndFullDocumentBothRenderToPdf() {
        byte[] fragment = DocumentConverter.htmlToPdf("<h1>Fragment</h1><p>body</p>");
        byte[] full = DocumentConverter.htmlToPdf("<!doctype html><html><head><title>Test</title></head><body><p>Full</p></body></html>");
        assertPdfStartsWithHeader(fragment);
        assertPdfStartsWithHeader(full);
        assertPdfContains(fragment, "Fragment", "body");
        assertPdfContains(full, "Full");
    }

    @Test void htmlToPdfStreamsWithoutBuffering() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        DocumentConverter.htmlToPdf("<p>streamed</p>", output);
        assertPdfContains(output.toByteArray(), "streamed");
    }

    @Test void pdfToHtmlRetainsTextEscapingAndPageSections() {
        byte[] pdf = createTwoPagePdf("first <tag> & text", "second page");
        String html = DocumentConverter.pdfToHtml(pdf);
        assertAll(
            () -> assertTrue(html.contains("class=\"pdf-page\"")),
            () -> assertTrue(html.contains("data-page=\"1\"")),
            () -> assertTrue(html.contains("data-page=\"2\"")),
            () -> assertTrue(html.contains("&lt;tag&gt;")),
            () -> assertTrue(html.contains("&amp;")),
            () -> assertTrue(html.contains("first")),
            () -> assertTrue(html.contains("second page"))
        );
    }

    @Test void pdfStreamApiProducesHtmlAndMarkdown() {
        byte[] pdf = createTwoPagePdf("stream PDF", "markdown page");
        String html = DocumentConverter.pdfToHtml(new ByteArrayInputStream(pdf));
        String markdown = DocumentConverter.pdfToMarkdown(new ByteArrayInputStream(pdf));
        assertTrue(html.contains("stream PDF"));
        assertTrue(markdown.contains("stream PDF"));
    }

    @ParameterizedTest(name = "{0}: {1} -> {2}")
    @MethodSource("conversionRoutes")
    void byteConversionMatrix(String name, DocumentFormat source, DocumentFormat target, String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        byte[] converted = DocumentConverter.convert(bytes, source, target);
        assertNotNull(converted);
        if (source == target) {
            assertArrayEquals(bytes, converted);
            assertNotSame(bytes, converted);
        } else if (target == DocumentFormat.PDF) {
            assertPdfStartsWithHeader(converted);
        } else {
            String text = new String(converted, StandardCharsets.UTF_8);
            assertFalse(text.isBlank());
        }
    }

    static Stream<Arguments> conversionRoutes() {
        String markdown = "# Route\n\n**bold**";
        String html = "<h1>Route</h1><p><strong>bold</strong></p>";
        return Stream.of(
            Arguments.of("markdown-html", DocumentFormat.MARKDOWN, DocumentFormat.HTML, markdown),
            Arguments.of("markdown-pdf", DocumentFormat.MARKDOWN, DocumentFormat.PDF, markdown),
            Arguments.of("html-markdown", DocumentFormat.HTML, DocumentFormat.MARKDOWN, html),
            Arguments.of("html-pdf", DocumentFormat.HTML, DocumentFormat.PDF, html),
            Arguments.of("markdown-copy", DocumentFormat.MARKDOWN, DocumentFormat.MARKDOWN, markdown),
            Arguments.of("html-copy", DocumentFormat.HTML, DocumentFormat.HTML, html)
        );
    }

    @Test void pdfRoutesExtractText(@TempDir Path tempDir) throws Exception {
        byte[] pdf = createTwoPagePdf("PDF route heading", "PDF route body");
        String html = new String(DocumentConverter.convert(pdf, DocumentFormat.PDF, DocumentFormat.HTML), StandardCharsets.UTF_8);
        String markdown = new String(DocumentConverter.convert(pdf, DocumentFormat.PDF, DocumentFormat.MARKDOWN), StandardCharsets.UTF_8);
        assertTrue(html.contains("PDF route heading"));
        assertTrue(html.contains("PDF route body"));
        assertTrue(markdown.contains("PDF route heading"));

        byte[] copy = DocumentConverter.convert(pdf, DocumentFormat.PDF, DocumentFormat.PDF);
        assertArrayEquals(pdf, copy);
        assertNotSame(pdf, copy);
    }

    @Test void fileConversionApiCoversEveryTextRoute(@TempDir Path tempDir) throws Exception {
        Path md = tempDir.resolve("source.md");
        Path html = tempDir.resolve("source.html");
        Path pdf = tempDir.resolve("source.pdf");
        Path roundTrip = tempDir.resolve("roundtrip.md");

        Files.writeString(md, "# File route\n\ntext", StandardCharsets.UTF_8);
        DocumentConverter.convertFile(md, DocumentFormat.MARKDOWN, html, DocumentFormat.HTML);
        assertTrue(Files.readString(html, StandardCharsets.UTF_8).contains("<h1>File route</h1>"));

        DocumentConverter.convertFile(html, DocumentFormat.HTML, md, DocumentFormat.MARKDOWN);
        assertTrue(Files.readString(md, StandardCharsets.UTF_8).contains("File route"));

        DocumentConverter.convertFile(md, DocumentFormat.MARKDOWN, pdf, DocumentFormat.PDF);
        DocumentConverter.convertFile(pdf, DocumentFormat.PDF, roundTrip, DocumentFormat.MARKDOWN);
        assertTrue(Files.readString(roundTrip, StandardCharsets.UTF_8).contains("File route"));
    }

    @Test void nullInputsAreRejectedWithClearNames() {
        assertThrows(NullPointerException.class, () -> DocumentConverter.markdownToHtml(null));
        assertThrows(NullPointerException.class, () -> DocumentConverter.htmlToMarkdown(null));
        assertThrows(NullPointerException.class, () -> DocumentConverter.htmlToPdf((String) null));
        assertThrows(NullPointerException.class, () -> DocumentConverter.pdfToHtml((byte[]) null));
        assertThrows(NullPointerException.class, () -> DocumentConverter.convert(null, DocumentFormat.HTML, DocumentFormat.PDF));
        assertThrows(NullPointerException.class, () -> DocumentConverter.convert(new byte[0], null, DocumentFormat.PDF));
        assertThrows(NullPointerException.class, () -> DocumentConverter.convert(new byte[0], DocumentFormat.PDF, null));
    }

    @Test void emptyAndInvalidPdfInputsFailClearly() {
        assertThrows(DocumentConversionException.class, () -> DocumentConverter.pdfToHtml(new byte[0]));
        assertThrows(DocumentConversionException.class, () -> DocumentConverter.pdfToHtml("not pdf".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DocumentConversionException.class, () -> DocumentConverter.pdfToMarkdown(new byte[0]));
    }

    @Test void malformedPdfStreamFailsWithConversionException() {
        assertThrows(DocumentConversionException.class,
            () -> DocumentConverter.pdfToHtml(new ByteArrayInputStream("not pdf".getBytes(StandardCharsets.UTF_8))));
    }

    private static byte[] createTwoPagePdf(String first, String second) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (String text : new String[]{first, second}) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(PDType1Font.HELVETICA, 12);
                    stream.newLineAtOffset(72, 720);
                    stream.showText(text);
                    stream.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void assertPdfStartsWithHeader(byte[] pdf) {
        assertTrue(pdf.length > 4);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    }

    private static void assertPdfContains(byte[] pdf, String... texts) {
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdf))) {
            String extracted = new PDFTextStripper().getText(document);
            for (String text : texts) assertTrue(extracted.contains(text), "Missing PDF text: " + text);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
