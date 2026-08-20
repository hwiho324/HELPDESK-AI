package com.skala.helpdesk.web;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.skala.helpdesk.advisor.AuditEvent;
import com.skala.helpdesk.advisor.AuditTrail;
import com.skala.helpdesk.domain.Ticket;
import com.skala.helpdesk.rag.ChunkView;
import com.skala.helpdesk.rag.IngestResult;
import com.skala.helpdesk.rag.IngestService;
import com.skala.helpdesk.repository.TicketRepository;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private static final int PREVIEW_LENGTH = 160;

    private final IngestService ingestService;
    private final VectorStore vectorStore;
    private final TicketRepository tickets;
    private final AuditTrail audit;

    public AdminController(IngestService ingestService, VectorStore vectorStore,
            TicketRepository tickets, AuditTrail audit) {
        this.ingestService = ingestService;
        this.vectorStore = vectorStore;
        this.tickets = tickets;
        this.audit = audit;
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public IngestResult ingest(
            @RequestPart MultipartFile file,
            @RequestParam(defaultValue = "POLICY") String docType,
            @RequestParam(defaultValue = "CS") String dept) {
        return ingestService.ingest(file.getResource(), docType, dept);
    }

    @GetMapping("/chunks")
    public List<ChunkView> inspect(
            @RequestParam String q,
            @RequestParam(defaultValue = "5") int topK) {
        int safeTopK = Math.max(1, Math.min(topK, 20));
        return vectorStore.similaritySearch(SearchRequest.builder()
                        .query(q)
                        .topK(safeTopK)
                        .build()).stream()
                .map(this::toView)
                .toList();
    }

    @GetMapping("/tickets/pending")
    public List<Ticket> pendingTickets() {
        return tickets.findPending();
    }

    @PostMapping("/tickets/{ticketNo}/approve")
    public Ticket approveTicket(
            @org.springframework.web.bind.annotation.PathVariable String ticketNo) {
        return tickets.approve(ticketNo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "승인 대기 티켓을 찾을 수 없습니다."));
    }

    @GetMapping("/audit")
    public List<AuditEvent> audit(
            @RequestParam(required = false, defaultValue = "") String traceId) {
        return audit.find(traceId);
    }

    private ChunkView toView(Document document) {
        return new ChunkView(
                metadata(document, "source"),
                metadata(document, "title"),
                metadata(document, "version"),
                document.getScore(),
                preview(document.getText()));
    }

    private String metadata(Document document, String key) {
        Object value = document.getMetadata().get(key);
        return value == null ? "unknown" : value.toString();
    }

    private String preview(String text) {
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= PREVIEW_LENGTH
                ? normalized
                : normalized.substring(0, PREVIEW_LENGTH) + "…";
    }
}
