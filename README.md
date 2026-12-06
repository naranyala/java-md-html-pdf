# Java Markdown / HTML / PDF Converter

A Java 17 utility library for common document conversions:

| From | To | Notes |
| --- | --- | --- |
| Markdown | HTML | CommonMark rendering |
| HTML | Markdown | HTML-to-Markdown conversion |
| HTML | PDF | HTML rendering with OpenHTMLtoPDF |
| Markdown | PDF | Markdown rendered to HTML, then PDF |
| PDF | HTML | Extracts text and preserves page boundaries and line breaks |
| PDF | Markdown | PDF text extraction followed by HTML-to-Markdown |

**PDF conversions are inherently lossy.** In particular, PDF-to-HTML extracts text; it does not recreate the original page layout, fonts, or images. HTML-to-PDF rendering is subject to OpenHTMLtoPDF's supported CSS and resource handling.

## Requirements

- JDK 17+
- Maven 3.8+

## Build and test

```sh
mvn test
```

## Use the library

```java
import com.naranyala.mdhtmlpdf.DocumentConverter;
import com.naranyala.mdhtmlpdf.DocumentFormat;

String html = DocumentConverter.markdownToHtml("# Hello\n\n**Markdown** to HTML");
String markdown = DocumentConverter.htmlToMarkdown("<h1>Hello</h1><p>HTML to Markdown</p>");
byte[] pdf = DocumentConverter.htmlToPdf("<h1>HTML to PDF</h1>");
String extractedHtml = DocumentConverter.pdfToHtml(pdf);
String extractedMarkdown = DocumentConverter.pdfToMarkdown(pdf);
byte[] markdownPdf = DocumentConverter.convert(
    "# Markdown to PDF".getBytes(java.nio.charset.StandardCharsets.UTF_8),
    DocumentFormat.MARKDOWN,
    DocumentFormat.PDF
);
```

`DocumentConverter.convert(byte[], DocumentFormat, DocumentFormat)` accepts UTF-8 bytes for Markdown and HTML and binary bytes for PDF. It supports Markdown→HTML/PDF, HTML→Markdown/PDF, PDF→HTML/Markdown, and same-format pass-through. PDF→PDF is a pass-through; other unsupported routes fail with `IllegalArgumentException`.

## Dependencies

- [CommonMark](https://github.com/commonmark/commonmark-java) for Markdown rendering
- [flexmark-java](https://github.com/vsch/flexmark-java) for HTML-to-Markdown conversion
- [OpenHTMLtoPDF](https://github.com/danfickle/openhtmltopdf) for PDF rendering
- [Apache PDFBox](https://pdfbox.apache.org/) for PDF text extraction
- [jsoup](https://jsoup.org/) for HTML normalization before rendering
