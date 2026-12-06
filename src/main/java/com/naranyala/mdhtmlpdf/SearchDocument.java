package com.naranyala.mdhtmlpdf;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/** Structured document content suitable for indexing by an external search system. */
public record SearchDocument(
        DocumentFormat sourceFormat,
        String title,
        String language,
        String description,
        List<ContentBlock> blocks) {
    public SearchDocument {
        Objects.requireNonNull(sourceFormat, "sourceFormat");
        blocks = List.copyOf(Objects.requireNonNull(blocks, "blocks"));
    }

    /** Joins content blocks in document order. Inline link/image records may repeat nearby text. */
    public String plainText() {
        return blocks.stream().map(ContentBlock::text).filter(text -> !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    /** A simple locale-independent normalization useful for basic full-text indexing. */
    public String normalizedText() {
        return Normalizer.normalize(plainText(), Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
