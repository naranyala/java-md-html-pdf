package com.naranyala.mdhtmlpdf;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Entities;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Central entry point for lossless text conversions and text-oriented PDF conversions. */
public final class DocumentConverter {
    private static final Charset UTF8 = StandardCharsets.UTF_8;
    private static final org.commonmark.parser.Parser MARKDOWN_PARSER = org.commonmark.parser.Parser.builder().build();
    private static final org.commonmark.renderer.html.HtmlRenderer HTML_RENDERER = org.commonmark.renderer.html.HtmlRenderer.builder().build();
    private static final FlexmarkHtmlConverter HTML_TO_MARKDOWN = FlexmarkHtmlConverter.builder().build();

    private DocumentConverter() {
    }

    public static String markdownToHtml(String markdown) {
        Objects.requireNonNull(markdown, "markdown");
        return HTML_RENDERER.render(MARKDOWN_PARSER.parse(markdown));
    }

    public static String htmlToMarkdown(String html) {
        Objects.requireNonNull(html, "html");
        return HTML_TO_MARKDOWN.convert(html);
    }

    public static byte[] htmlToPdf(String html) {
        Objects.requireNonNull(html, "html");
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            htmlToPdf(html, output);
            return output.toByteArray();
        } catch (Exception e) {
            throw documentConversionException("Could not convert HTML to PDF", e);
        }
    }

    /** Streams HTML into PDF. */
    public static void htmlToPdf(String html, OutputStream pdfOutput) {
        Objects.requireNonNull(html, "html");
        Objects.requireNonNull(pdfOutput, "pdfOutput");
        try {
            new PdfRendererBuilder()
                    .withHtmlContent(toXhtmlDocument(html), null)
                    .toStream(pdfOutput)
                    .run();
        } catch (Exception e) {
            throw documentConversionException("Could not convert HTML to PDF", e);
        }
    }

    /** Creates text-preserving HTML from a PDF. */
    public static String pdfToHtml(byte[] pdf) {
        Objects.requireNonNull(pdf, "pdf");
        if (pdf.length < 5) {
            throw new DocumentConversionException("Input is not a valid PDF", null);
        }
        try (InputStream input = new ByteArrayInputStream(pdf)) {
            return pdfToHtml(input);
        } catch (IOException e) {
            throw documentConversionException("Could not read PDF", e);
        }
    }

    /** Reads PDF bytes from a stream and extracts text-preserving HTML. */
    public static String pdfToHtml(InputStream pdfInput) {
        Objects.requireNonNull(pdfInput, "pdfInput");
        try (PDDocument document = PDDocument.load(pdfInput)) {
            String text = new PDFTextStripper().getText(document);
            String[] pages = text.split("\\f", -1);
            StringBuilder html = new StringBuilder("<!doctype html><html><head><meta charset=\"UTF-8\"></head><body>");
            for (int i = 0; i < pages.length; i++) {
                if (i == pages.length - 1 && pages[i].isEmpty()) {
                    continue;
                }
                html.append("<section class=\"pdf-page\" data-page=\"").append(i + 1)
                        .append("\"><pre>").append(escapeHtml(pages[i])).append("</pre></section>");
            }
            return html.append("</body></html>").toString();
        } catch (IOException e) {
            throw documentConversionException("Could not read PDF", e);
        }
    }

    public static byte[] markdownToPdf(String markdown) {
        return htmlToPdf(markdownToHtml(markdown));
    }

    public static String pdfToMarkdown(byte[] pdf) {
        return htmlToMarkdown(pdfToHtml(pdf));
    }

    public static String pdfToMarkdown(InputStream pdfInput) {
        return htmlToMarkdown(pdfToHtml(pdfInput));
    }

    /** Reads and writes text or PDF files according to source and target formats. */
    public static void convertFile(Path source, DocumentFormat sourceFormat,
                                   Path target, DocumentFormat targetFormat) throws IOException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(sourceFormat, "sourceFormat");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(targetFormat, "targetFormat");

        if (sourceFormat == DocumentFormat.PDF) {
            try (InputStream input = Files.newInputStream(source)) {
                if (targetFormat == DocumentFormat.HTML) {
                    Files.writeString(target, pdfToHtml(input), UTF8);
                    return;
                }
                if (targetFormat == DocumentFormat.MARKDOWN) {
                    Files.writeString(target, pdfToMarkdown(input), UTF8);
                    return;
                }
                if (targetFormat == DocumentFormat.PDF) {
                    Files.copy(source, target);
                    return;
                }
            }
        } else {
            String text = Files.readString(source, UTF8);
            if (targetFormat == DocumentFormat.PDF) {
                try (OutputStream output = Files.newOutputStream(target)) {
                    if (sourceFormat == DocumentFormat.HTML) {
                        htmlToPdf(text, output);
                    } else if (sourceFormat == DocumentFormat.MARKDOWN) {
                        htmlToPdf(markdownToHtml(text), output);
                    } else {
                        throw unsupported(sourceFormat, targetFormat);
                    }
                }
                return;
            }
            byte[] output;
            if (sourceFormat == targetFormat) {
                Files.write(target, text.getBytes(UTF8));
                return;
            }
            if (sourceFormat == DocumentFormat.MARKDOWN && targetFormat == DocumentFormat.HTML) {
                output = markdownToHtml(text).getBytes(UTF8);
            } else if (sourceFormat == DocumentFormat.HTML && targetFormat == DocumentFormat.MARKDOWN) {
                output = htmlToMarkdown(text).getBytes(UTF8);
            } else {
                throw unsupported(sourceFormat, targetFormat);
            }
            Files.write(target, output);
            return;
        }
        throw unsupported(sourceFormat, targetFormat);
    }

    /** Generic conversion matrix with UTF-8 text and binary PDF inputs. */
    public static byte[] convert(byte[] input, DocumentFormat source, DocumentFormat target) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) return input.clone();

        if (source == DocumentFormat.PDF) {
            if (target == DocumentFormat.HTML) return pdfToHtml(input).getBytes(UTF8);
            if (target == DocumentFormat.MARKDOWN) return pdfToMarkdown(input).getBytes(UTF8);
            throw unsupported(source, target);
        }

        String text = new String(input, UTF8);
        if (source == DocumentFormat.MARKDOWN) {
            if (target == DocumentFormat.HTML) return markdownToHtml(text).getBytes(UTF8);
            if (target == DocumentFormat.PDF) return markdownToPdf(text);
        } else if (source == DocumentFormat.HTML) {
            if (target == DocumentFormat.MARKDOWN) return htmlToMarkdown(text).getBytes(UTF8);
            if (target == DocumentFormat.PDF) return htmlToPdf(text);
        }
        throw unsupported(source, target);
    }

    private static String toXhtmlDocument(String html) {
        Document document = Jsoup.parse(html);
        document.outputSettings()
                .syntax(Document.OutputSettings.Syntax.xml)
                .escapeMode(Entities.EscapeMode.xhtml)
                .charset(UTF8)
                .prettyPrint(false);
        if (document.head().selectFirst("meta[charset]") == null) {
            document.head().prependElement("meta").attr("charset", "UTF-8");
        }
        return "<!DOCTYPE html>" + document.outerHtml();
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static DocumentConversionException documentConversionException(String message, Throwable cause) {
        return new DocumentConversionException(message, cause);
    }

    private static IllegalArgumentException unsupported(DocumentFormat source, DocumentFormat target) {
        return new IllegalArgumentException("Unsupported conversion: " + source + " to " + target);
    }
}
