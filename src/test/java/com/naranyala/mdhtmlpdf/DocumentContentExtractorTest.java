package com.naranyala.mdhtmlpdf;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DocumentContentExtractorTest {
    @Test
    void extractsHtmlMetadataSemanticBlocksAndAttributes() {
        String html = "<html lang='en'><head><title>Search title</title><meta name='description' content='A description'></head>"
                + "<body><h2 id='intro'>Introduction</h2><p>Searchable paragraph <a href='/more'>details</a>.</p>"
                + "<ul><li>First item</li></ul><pre><code>select * from docs</code></pre>"
                + "<table><tr><th>Name</th><td>Ada</td></tr></table><img src='ada.png' alt='Ada portrait'>"
                + "<script>must not be indexed</script></body></html>";
        SearchDocument result = DocumentContentExtractor.extract(html, DocumentFormat.HTML);
        assertEquals("Search title", result.title());
        assertEquals("en", result.language());
        assertEquals("A description", result.description());
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("heading") && b.text().equals("Introduction")));
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("link") && b.attributes().get("href").equals("/more")));
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("code_block") && b.text().contains("select * from docs")));
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("table_cell") && b.text().equals("Ada")));
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("image") && b.attributes().get("src").equals("ada.png")));
        assertFalse(result.plainText().contains("must not be indexed"));
        assertEquals(result.blocks().size(), result.blocks().stream().map(ContentBlock::ordinal).distinct().count());
    }

    @Test
    void extractsMarkdownIntoSearchableBlocks() {
        SearchDocument result = DocumentContentExtractor.extract("# Hello\n\nA **searchable** paragraph\n\n- first\n- second", DocumentFormat.MARKDOWN);
        assertEquals(DocumentFormat.MARKDOWN, result.sourceFormat());
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("heading") && b.text().equals("Hello")));
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("list_item") && b.text().equals("first")));
        assertTrue(result.normalizedText().contains("searchable"));
    }

    @Test
    void extractsPdfLinesWithPageNumbers() {
        byte[] pdf = DocumentConverter.htmlToPdf("<p>First searchable line</p><p>Second searchable line</p>");
        SearchDocument result = DocumentContentExtractor.extract(pdf, DocumentFormat.PDF);
        assertEquals(DocumentFormat.PDF, result.sourceFormat());
        assertTrue(result.blocks().stream().anyMatch(b -> b.type().equals("pdf_line") && b.text().contains("First searchable line")));
        assertTrue(result.blocks().stream().allMatch(b -> b.pageNumber() == null || b.pageNumber() >= 1));
    }

    @Test
    void normalizedTextAppliesUnicodeAndWhitespaceNormalization() {
        SearchDocument document = new SearchDocument(DocumentFormat.HTML, null, null, null,
                java.util.List.of(new ContentBlock(0, "paragraph", "ＦＯＯ   Bar", null, Map.of())));
        assertEquals("foo bar", document.normalizedText());
    }

    @Test
    void extractFromUtf8Path(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("input.md");
        Files.writeString(file, "# Café", StandardCharsets.UTF_8);
        assertTrue(DocumentContentExtractor.extract(file, DocumentFormat.MARKDOWN).plainText().contains("Café"));
    }

    @Test
    void rejectsPdfAsString() {
        assertThrows(IllegalArgumentException.class,
                () -> DocumentContentExtractor.extract("pdf", DocumentFormat.PDF));
    }
}
