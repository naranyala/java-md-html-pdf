# Production-readiness TODOs

This checklist tracks the work required to move `java-md-html-pdf` from an early prototype to a dependable, documented Java library. Items are intentionally not marked complete until they are implemented and verified. Do not claim test or build success until a Java/Maven toolchain has run them.

## P0 — Establish a trustworthy baseline

- [ ] **Run and repair the full build**: run `mvn clean verify` with JDK 17; resolve compile errors, dependency conflicts, test failures, and warnings that indicate real defects. Record the JDK/Maven versions and result in CI.
- [ ] **Add CI**: run tests and package verification on every pull request, at minimum on JDK 17; add a newer supported JDK once compatibility policy is decided. Ensure fixtures are available to tests and that failures block merges.
- [ ] **Audit the current implementation and tests**: inspect converter and extractor edge cases, verify test assertions against actual library output, and fix discovered defects. Existing tests have been authored but have not yet been run in the available environment.
- [ ] **Add stable PDF test fixtures**: check in a small, redistributable, text-based PDF with known multi-page content and expected extraction results. Test the actual PDF resource through byte, stream, and path APIs. Keep separate generated-PDF rendering tests; do not treat a PDF generated during the test as the only real-file extraction fixture.
- [ ] **Complete test fixture coverage**: check in representative Markdown and HTML fixtures plus expected metadata/block outputs. Include UTF-8, empty input, malformed HTML, table/list/code/link/image content, multiple pages, and unsupported/corrupt PDF cases.
- [ ] **Make test outputs deterministic**: avoid brittle assertions on formatting that dependency versions can change; compare semantic blocks, normalized text, page associations, and stable metadata instead.

## P0 — Secure and bound document processing

- [ ] **Define an explicit resource-loading policy for HTML-to-PDF**: prevent unintended local-file access and network/SSRF access by default; document and test any supported resource resolver or allowlist. Verify behavior for `file:`, loopback/private network, redirects, and remote resources.
- [ ] **Add configurable resource limits**: set documented maximum input bytes, PDF page count, extracted text size, and conversion time where supported. Fail with clear exceptions rather than unbounded memory or CPU consumption.
- [ ] **Harden PDF handling**: test empty, truncated, malformed, encrypted/password-protected, oversized, and unusual PDFs. Define password support policy and ensure resources are closed on every path.
- [ ] **Harden HTML handling**: test malformed and deeply nested markup, hostile attributes, scripts/styles, embedded data URLs, and resource references. Clarify that extraction is not an HTML sanitizer and that output must be escaped/sanitized before display.
- [ ] **Define exception behavior**: consistently distinguish invalid arguments, unsupported conversion routes, malformed input, resource-limit violations, and renderer/extraction failures. Preserve useful causes without leaking sensitive document content in messages/logs.
- [ ] **Check dependency health**: review direct and transitive dependencies for supported versions and known vulnerabilities; add automated dependency/security update monitoring and a documented update process.

## P1 — Make conversion behavior complete and predictable

- [ ] **Publish a conversion capability matrix**: state precisely which source/target routes are supported and which are pass-throughs. Avoid implying lossless or visual PDF round trips.
- [ ] **Specify same-format semantics**: confirm byte pass-through behavior, including whether invalid bytes are accepted when source and target formats match; test it and document it.
- [ ] **Improve stream APIs**: support stream-based conversion without silently closing caller-owned streams, document ownership, and avoid unnecessary buffering for large documents. Add tests for stream closure and I/O failures.
- [ ] **Add converter options**: provide immutable options/builders for PDF page size, margins, base URI/resource resolver, font configuration, PDF metadata, and extraction behavior, with safe defaults and validation.
- [ ] **Make charset handling explicit**: accept or document UTF-8 for Markdown/HTML, define behavior for BOMs and invalid byte sequences, and test non-ASCII text end to end.
- [ ] **Improve PDF text extraction**: expose configurable page range and reading-order behavior; test headers/footers, columns, whitespace, ligatures, and page boundaries. Clearly label properties that PDFBox cannot reliably reconstruct.
- [ ] **Document rendering constraints**: list supported CSS/resource/font behavior and explain that browser-equivalent rendering is not guaranteed.
- [ ] **Define empty-document behavior**: test blank Markdown/HTML/PDF, blank pages, and documents containing only metadata or images.

## P1 — Stabilize search extraction for indexing

- [ ] **Version the extraction schema**: add a schema version and stable documented block-type names/attribute keys. Treat changes as compatibility-sensitive.
- [ ] **Improve source locations**: include useful source positions where supported (Markdown line ranges, HTML element identifiers/order, PDF page and line/block index); represent unknown locations explicitly.
- [ ] **Clarify duplicate text semantics**: choose whether inline links/images are supplemental blocks or whether parent block text excludes them; document and test the behavior so consumers can avoid double-indexing.
- [ ] **Improve semantic coverage**: test and document headings, paragraphs, nested lists, tables with coordinates/header relationships, code language, blockquotes, links, images/alt text, document metadata, and PDF page blocks.
- [ ] **Make extraction safe for indexing**: define handling for hidden content, script/style/template/noscript, duplicate IDs, empty alt text, repeated whitespace, and invalid HTML. Do not describe the extractor as providing complete visual content.
- [ ] **Support caller metadata**: allow a caller-provided document ID/source URI without deriving it unsafely from a path; preserve it in the structured result or a documented wrapper.
- [ ] **Provide serialization examples**: verify records serialize cleanly with a common JSON mapper and provide field mapping guidance for external search engines without binding the core library to one vendor.
- [ ] **Document OCR boundary**: explicitly state that image-only/scanned PDF content is not searchable without an optional OCR integration; do not imply every piece of visible content can be extracted.

## P1 — API and operational readiness

- [ ] **Review public API consistency**: use consistent overloads for `String`, `byte[]`, `InputStream`/`OutputStream`, and `Path`; document nullability, ownership, blocking behavior, and checked/runtime exceptions.
- [ ] **Avoid ambiguous responsibilities**: keep conversion and content extraction as distinct APIs; define whether `convertFile` overwrites targets, creates parent directories, handles same input/output paths, and uses atomic writes.
- [ ] **Add lifecycle/concurrency tests**: verify shared parser/converter objects are safe for concurrent calls, or change to per-call instances if they are not. Exercise multiple simultaneous documents.
- [ ] **Add logging policy**: avoid logging document bodies, paths, or sensitive metadata by default; let applications control logging.
- [ ] **Document Java/module compatibility**: identify supported JDKs, dependency footprint, thread-safety, and any platform limitations.

## P2 — Release and maintainability

- [ ] **Add library metadata**: license, SCM/developer information, source JAR, Javadoc JAR, and Maven Central publication configuration (only after ownership and release credentials are configured).
- [ ] **Define versioning policy**: follow semantic versioning after the public API/schema is declared stable; document deprecation and compatibility expectations.
- [ ] **Generate and validate Javadocs**: document all public types/methods, examples, limitations, and exceptions; make missing docs visible in CI.
- [ ] **Add consumer verification**: build a small downstream sample using the published artifact and verify documented snippets compile and execute.
- [ ] **Add performance and memory tests**: benchmark representative small/large Markdown, HTML, and PDF documents; record throughput and memory baselines before making optimization claims.
- [ ] **Add release checklist**: changelog, dependency review, clean verification build, artifact checksum/signing policy, and release notes.

## Definition of production-ready

- [ ] CI is green on the declared supported JDKs, and the full Maven verification has been run and recorded.
- [ ] Security/resource policies are explicit and tested, especially external resource loading during PDF rendering.
- [ ] Conversion routes, lossiness, exception semantics, and stream/file ownership are documented and verified.
- [ ] Search extraction schema and known omissions are versioned and documented.
- [ ] Real checked-in Markdown, HTML, and PDF fixtures validate representative content and expected structure.
- [ ] Release metadata, licensing, versioning, and consumer-facing examples are complete.
