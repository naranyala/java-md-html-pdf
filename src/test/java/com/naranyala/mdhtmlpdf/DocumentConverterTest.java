package com.naranyala.mdhtmlpdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentConverterTest {
    @Test
    void convertsMarkdownToHtml() {
        String html = DocumentConverter.markdownToHtml("# Hello\n\n**world**");
        assertTrue(html.contains("<h1>Hello</h1>"));
        assertTrue(html.contains("<strong>world</strong>"));
    }

    @Test
    void convertsHtmlToMarkdown() {
        String markdown = DocumentConverter.htmlToMarkdown("<h1>Hello</h1><p><strong>world</strong></p>");
        assertTrue(markdown.contains("Hello"));
        assertTrue(markdown.contains("**world**"));
    }

    @Test
    void convertsHtmlToPdfAndExtractsTextAsHtml() throws Exception {
        byte[] pdf = DocumentConverter.htmlToPdf("<h1>PDF heading</h1><p>PDF body</p>");
        assertTrue(pdf.length > 0);
        String extractedHtml = DocumentConverter.pdfToHtml(pdf);
        assertTrue(extractedHtml.contains("PDF heading"));
        assertTrue(extractedHtml.contains("PDF body"));
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdf))) {
            assertTrue(new PDFTextStripper().getText(document).contains("PDF heading"));
        }
    }

    @Test
    void convertsMarkdownToPdfAndBackToMarkdown() {
        byte[] pdf = DocumentConverter.convert("# Round trip".getBytes(StandardCharsets.UTF_8),
                DocumentFormat.MARKDOWN, DocumentFormat.PDF);
        String markdown = new String(DocumentConverter.convert(pdf, DocumentFormat.PDF, DocumentFormat.MARKDOWN),
                StandardCharsets.UTF_8);
        assertTrue(markdown.contains("Round trip"));
    }

    @Test
    void sameFormatConversionReturnsCopy() {
        byte[] input = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] result = DocumentConverter.convert(input, DocumentFormat.HTML, DocumentFormat.HTML);
        assertEquals("hello", new String(result, StandardCharsets.UTF_8));
        assertTrue(result != input);
    }
}
