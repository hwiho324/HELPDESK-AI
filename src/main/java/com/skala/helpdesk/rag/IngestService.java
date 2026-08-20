package com.skala.helpdesk.rag;

import static java.time.LocalDate.now;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class IngestService {

    private final VectorStore vectorStore;
    private final TokenTextSplitter splitter;

    public IngestService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(800)
                .withMinChunkSizeChars(350)
                .build();
    }

    public IngestResult ingest(Resource file, String docType, String dept) {
        String source = requireFilename(file);
        String version = now().toString();

        // 재인제스트 시 같은 문서 청크가 누적되지 않도록 문서 단위로 교체한다.
        vectorStore.delete(new FilterExpressionBuilder().eq("source", source).build());

        List<Document> raw = new TikaDocumentReader(file).get();
        List<Document> chunks = splitter.apply(raw);
        List<Document> enriched = chunks.stream()
                .map(chunk -> enrich(chunk, source, docType, dept, version))
                .toList();

        if (!enriched.isEmpty()) {
            vectorStore.add(enriched);
        }
        return new IngestResult(source, version, enriched.size());
    }

    private Document enrich(Document chunk, String source, String docType,
            String dept, String version) {
        Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());
        metadata.put("source", source);
        metadata.put("title", titleOf(source));
        metadata.put("version", version);
        metadata.put("docType", normalize(docType, "POLICY"));
        metadata.put("dept", normalize(dept, "CS"));
        return new Document(chunk.getText(), metadata);
    }

    private String requireFilename(Resource file) {
        if (file == null || !file.exists() || !StringUtils.hasText(file.getFilename())) {
            throw new IllegalArgumentException("파일과 파일명이 필요합니다.");
        }
        return file.getFilename();
    }

    private String titleOf(String source) {
        int dot = source.lastIndexOf('.');
        return dot > 0 ? source.substring(0, dot) : source;
    }

    private String normalize(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }
}

