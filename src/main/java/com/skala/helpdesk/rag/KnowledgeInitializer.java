package com.skala.helpdesk.rag;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import com.skala.helpdesk.config.HelpDeskProperties;

@Component
public class KnowledgeInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeInitializer.class);
    private static final List<String> DOCUMENTS = List.of(
            "return-policy.md", "shipping-policy.md", "membership.md");

    private final IngestService ingestService;
    private final ResourceLoader resourceLoader;
    private final HelpDeskProperties properties;

    public KnowledgeInitializer(IngestService ingestService,
            ResourceLoader resourceLoader,
            HelpDeskProperties properties) {
        this.ingestService = ingestService;
        this.resourceLoader = resourceLoader;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.ingest().auto()) {
            return;
        }
        int chunks = DOCUMENTS.stream().mapToInt(this::ingest).sum();
        log.info("상담 규정 {}종, {}개 청크를 PGvector에 적재했습니다.", DOCUMENTS.size(), chunks);
    }

    private int ingest(String filename) {
        Resource resource = resourceLoader.getResource("classpath:helpdesk-docs/" + filename);
        return ingestService.ingest(resource, "POLICY", "CS").chunks();
    }
}

