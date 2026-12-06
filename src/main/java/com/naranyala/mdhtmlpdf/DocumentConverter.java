package com.naranyala.mdhtmlpdf;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Entities;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Central entry point for conversions among Markdown, HTML, and PDF.
 *
 * <p>PDF-to-HTML is text-oriented: it preserves extracted text and page breaks,
 * but cannot reconstruct the original PDF's exact layout, typography, or images.
 * Conversion to or from PDF may therefore be lossy.</p>
 */
public final class DocumentConverter {
    private static final Parser MARKDOWN_PARSER = Parser.builder().build();
    private static final HtmlRenderer HTML_RENDERER = HtmlRenderer.builder().build();
    private static final FlexmarkHtmlConverter HTML_TO_MARKDOWN = FlexmarkHtmlConverter.builder().build();

    private DocumentConverter() {
    }

    /** Converts Markdown source to HTML. */
    public static String markdownToHtml(String markdown) {
        Objects.requireNonNull(markdown, "markdown");
        return HTML_RENDERER.render(MARKDOWN_PARSER.parse(markdown));
    }

    /** Converts HTML to Markdown. */
    public static String htmlToMarkdown(String html) {
        Objects.requireNonNull(html, "html");
        return HTML_TO_MARKDOWN.convert(html);
    }

    /** Converts HTML to PDF bytes. The input may be an HTML fragment or full document. */
    public static byte[] htmlToPdf(String html) {
        Objects.requireNonNull(html, "html");
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            String xhtml = toXhtmlDocument(html);
            new PdfRendererBuilder()
                    .withHtmlContent(xhtml, null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        } catch (Exception e) {
            throw new DocumentConversionException("Could not convert HTML to PDF", e);
        }
    }

    /**
     * Extracts PDF text as HTML, retaining page boundaries and line breaks.
     * This is not a visual/layout-faithful PDF-to-HTML renderer.
     */
    public static String pdfToHtml(byte[] pdf) {
        Objects.requireNonNull(pdf, "pdf");
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdf))) {
            String text = new PDFTextStripper().getText(document);
            String[] pages = text.split("\\f", -1);
            StringBuilder html = new StringBuilder("<!doctype html><html><head><meta charset=\"UTF-8\"></head><body>");
            for (int i = 0; i < pages.length; i++) {
                // PDFTextStripper may include one trailing form-feed after the last page.
                if (i == pages.length - 1 && pages[i].isEmpty()) {
                    continue;
                }
                html.append("<section class=\"pdf-page\" data-page=\"").append(i + 1).append("\"><pre>")
                        .append(escapeHtml(pages[i]))
                        .append("</pre></section>");
            }
            return html.append("</body></html>").toString();
        } catch (IOException e) {
            throw new DocumentConversionException("Could not read PDF", e);
        }
    }

    /** Converts Markdown source directly to PDF via HTML. */
    public static byte[] markdownToPdf(String markdown) {
        return htmlToPdf(markdownToHtml(markdown));
    }

    /** Converts PDF bytes to Markdown via text-oriented HTML extraction. */
    public static String pdfToMarkdown(byte[] pdf) {
        return htmlToMarkdown(pdfToHtml(pdf));
    }

    /**
     * Converts a document represented as bytes. Text formats use UTF-8; PDF is binary.
     * Supported routes include Markdown &lt;-&gt; HTML, HTML -&gt; PDF,
     * Markdown -&gt; PDF, PDF -&gt; HTML, and PDF -&gt; Markdown.
     */
    public static byte[] convert(byte[] input, DocumentFormat source, DocumentFormat target) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) {
            return input.clone();
        }

        String text;
        if (source == DocumentFormat.PDF) {
            if (target == DocumentFormat.HTML) {
                return pdfToHtml(input).getBytes(StandardCharsets.UTF_8);
            }
            if (target == DocumentFormat.MARKDOWN) {
                return pdfToMarkdown(input).getBytes(StandardCharsets.UTF_8);
            }
            throw unsupported(source, target);
        }

        text = new String(input, StandardCharsets.UTF_8);
        if (source == DocumentFormat.MARKDOWN) {
            if (target == DocumentFormat.HTML) {
                return markdownToHtml(text).getBytes(StandardCharsets.UTF_8);
            }
            if (target == DocumentFormat.PDF) {
                return markdownToPdf(text);
            }
        } else if (source == DocumentFormat.HTML) {
            if (target == DocumentFormat.MARKDOWN) {
                return htmlToMarkdown(text).getBytes(StandardCharsets.UTF_8);
            }
            if (target == DocumentFormat.PDF) {
                return htmlToPdf(text);
            }
        }
        throw unsupported(source, target);
    }

    private static String toXhtmlDocument(String html) {
        Document document = Jsoup.parse(html);
        document.outputSettings()
                .syntax(Document.OutputSettings.Syntax.xml)
                .escapeMode(Entities.EscapeMode.xhtml)
                .charset(StandardCharsets.UTF_8)
                .prettyPrint(false);
        if (document.head().selectFirst("meta[charset]") == null) {
            document.head().prependElement("meta").attr("charset", "UTF-8");
        }
        return "<!DOCTYPE html>" + document.outerHtml();
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static IllegalArgumentException unsupported(DocumentFormat source, DocumentFormat target) {
        return new IllegalArgumentException("Unsupported conversion: " + source + " to " + target);
    }
}
