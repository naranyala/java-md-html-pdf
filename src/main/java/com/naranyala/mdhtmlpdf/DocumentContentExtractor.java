package com.naranyala.mdhtmlpdf;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.parser.Parser;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Extracts semantic, ordered content blocks without tying the library to a search engine. */
public final class DocumentContentExtractor {
    private static final String BLOCK_SELECTOR = "h1,h2,h3,h4,h5,h6,p,pre,blockquote,li,caption,tr,td,th,a,img";

    private DocumentContentExtractor() { }

    /** Extracts from UTF-8 Markdown or HTML. PDF must be provided as bytes or a file. */
    public static SearchDocument extract(String content, DocumentFormat format) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(format, "format");
        if (format == DocumentFormat.PDF) {
            throw new IllegalArgumentException("PDF content must be supplied as bytes or a file");
        }
        String html = format == DocumentFormat.MARKDOWN
                ? DocumentConverter.markdownToHtml(content) : content;
        return extractHtml(html, format);
    }

    /** Extracts from UTF-8 Markdown/HTML bytes or binary PDF bytes. */
    public static SearchDocument extract(byte[] content, DocumentFormat format) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(format, "format");
        if (format == DocumentFormat.PDF) {
            return extractHtml(DocumentConverter.pdfToHtml(content), format);
        }
        return extract(new String(content, StandardCharsets.UTF_8), format);
    }

    /** Extracts from a document file, reading text formats as UTF-8. */
    public static SearchDocument extract(Path path, DocumentFormat format) throws IOException {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(format, "format");
        if (format == DocumentFormat.PDF) {
            return extract(Files.readAllBytes(path), format);
        }
        return extract(Files.readString(path, StandardCharsets.UTF_8), format);
    }

    private static SearchDocument extractHtml(String html, DocumentFormat format) {
        org.jsoup.nodes.Document document = Jsoup.parse(html);
        document.select("script,style,noscript,template").remove();
        document.outputSettings().escapeMode(Entities.EscapeMode.xhtml);

        String title = nonBlank(document.title());
        String language = nonBlank(document.select("html").attr("lang"));
        Element descriptionTag = document.selectFirst("meta[name=description]");
        String description = descriptionTag == null ? null : nonBlank(descriptionTag.attr("content"));

        List<ContentBlock> blocks = new ArrayList<>();
        Elements elements = document.select(BLOCK_SELECTOR);
        for (Element element : elements) {
            if (element.closest("script,style,noscript,template") != null) continue;
            if (element.normalName().equals("a") && element.closest("pre") != null) continue;
            String type = blockType(element);
            String text = element.normalName().equals("img")
                    ? nonBlank(element.attr("alt")) : nonBlank(element.text());
            // Keep image records even without alt text so the source remains indexable.
            if (text == null && !element.normalName().equals("img")) continue;

            Map<String, String> attributes = selectedAttributes(element);
            Element pageSection = element.closest("section.pdf-page");
            Integer pageNumber = null;
            if (pageSection != null) {
                try {
                    pageNumber = Integer.valueOf(pageSection.attr("data-page"));
                } catch (NumberFormatException ignored) {
                    // Unknown page metadata is represented as null.
                }
            }
            if (format == DocumentFormat.PDF && element.normalName().equals("pre")) {
                int page = pageNumber == null ? 1 : pageNumber;
                String[] lines = element.wholeText().split("\\R");
                for (String line : lines) {
                    String lineText = nonBlank(line);
                    if (lineText != null) {
                        blocks.add(new ContentBlock(blocks.size(), "pdf_line", lineText, page, attributes));
                    }
                }
            } else {
                blocks.add(new ContentBlock(blocks.size(), type, text == null ? "" : text, pageNumber, attributes));
            }
        }
        return new SearchDocument(format, title, language, description, blocks);
    }

    private static String blockType(Element element) {
        String tag = element.normalName();
        if (tag.matches("h[1-6]")) return "heading";
        return switch (tag) {
            case "p" -> "paragraph";
            case "pre" -> "code_block";
            case "blockquote" -> "blockquote";
            case "li" -> "list_item";
            case "caption" -> "table_caption";
            case "tr" -> "table_row";
            case "td", "th" -> "table_cell";
            case "a" -> "link";
            case "img" -> "image";
            default -> tag;
        };
    }

    private static Map<String, String> selectedAttributes(Element element) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String key : List.of("id", "class", "href", "src", "alt", "title", "name", "scope")) {
            if (element.hasAttr(key)) values.put(key, element.attr(key));
        }
        if (element.normalName().matches("h[1-6]")) {
            values.put("level", element.normalName().substring(1));
        }
        return values;
    }

    private static String nonBlank(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
