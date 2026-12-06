# Java Markdown / HTML / PDF Converter

A Java 17 utility library for converting Markdown, HTML, and PDF and extracting search-ready structured content.

## Search and indexing integration

The library does not own an index or dictate a search engine. `DocumentContentExtractor` emits a `SearchDocument` with document metadata and an ordered list of typed `ContentBlock` records. Records are simple Java values suitable for JSON serialization (for example with Jackson), mapping to Elasticsearch/OpenSearch fields, or indexing in another external system.

```java
SearchDocument document = DocumentContentExtractor.extract(markdown, DocumentFormat.MARKDOWN);
for (ContentBlock block : document.blocks()) {
    // Index documentId + block.ordinal as a stable per-document key.
    // Store block.type, block.text, block.pageNumber, and block.attributes as fields.
    searchIndex.index(documentId, block);
}
String fullText = document.plainText();
String normalized = document.normalizedText();
```

Blocks preserve document order and common semantic structure: headings, paragraphs, code blocks, blockquotes, list items, table captions/rows/cells, links, and images. Attributes preserve useful IDs, URLs, alt text, classes, and titles. PDF text is emitted as page-aware line records. Scripts and other non-visible code/style containers are omitted. `plainText()` concatenates the records; inline links and images are supplemental records and can repeat text that also appears in their parent paragraph. For production indexing, typically index block text with type/page metadata and optionally build a separate deduplicated document-level field.

Extraction is available from strings, UTF-8/binary bytes, and files:

```java
SearchDocument fromHtml = DocumentContentExtractor.extract(html, DocumentFormat.HTML);
SearchDocument fromMarkdown = DocumentContentExtractor.extract(markdown, DocumentFormat.MARKDOWN);
SearchDocument fromPdf = DocumentContentExtractor.extract(pdfBytes, DocumentFormat.PDF);
SearchDocument fromFile = DocumentContentExtractor.extract(path, DocumentFormat.PDF);
```

## Conversion support

| From | To | Notes |
| --- | --- | --- |
| Markdown | HTML | CommonMark rendering |
| HTML | Markdown | HTML-to-Markdown conversion |
| HTML | PDF | HTML rendering with OpenHTMLtoPDF |
| Markdown | PDF | Markdown rendered to HTML, then PDF |
| PDF | HTML | Text extraction with page boundaries; not a visual reconstruction |
| PDF | Markdown | PDF text extraction followed by HTML-to-Markdown |

PDF conversions are inherently lossy: text extraction cannot restore the source layout, fonts, or images. Requirements: JDK 17+ and Maven 3.8+. Run tests with `mvn test`.

## Conversion example

```java
String html = DocumentConverter.markdownToHtml("# Hello\n\n**Markdown** to HTML");
String markdown = DocumentConverter.htmlToMarkdown("<h1>Hello</h1><p>HTML to Markdown</p>");
byte[] pdf = DocumentConverter.htmlToPdf("<h1>HTML to PDF</h1>");
String extractedHtml = DocumentConverter.pdfToHtml(pdf);
String extractedMarkdown = DocumentConverter.pdfToMarkdown(pdf);
```
