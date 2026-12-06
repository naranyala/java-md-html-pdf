package com.naranyala.mdhtmlpdf;

import java.util.Map;
import java.util.Objects;

/** One searchable, semantically typed piece of document content. */
public record ContentBlock(
        int ordinal,
        String type,
        String text,
        Integer pageNumber,
        Map<String, String> attributes) {
    public ContentBlock {
        if (ordinal < 0) throw new IllegalArgumentException("ordinal must be non-negative");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(text, "text");
        attributes = Map.copyOf(Objects.requireNonNull(attributes, "attributes"));
    }
}
