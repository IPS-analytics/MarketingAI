package vitua.kotler.ai.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vitua.kotler.ai.dtos.KbDocumentRequest;
import vitua.kotler.ai.entitys.KbDocumentEntity;
import vitua.kotler.ai.repository.KbDocumentRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KbService {

    private final KbDocumentRepository kbDocumentRepository;
    private final IntegrationDataService integrationDataService;

    @Transactional
    public KbDocumentEntity add(Long userId, KbDocumentRequest req) {
        if (req.getContent() == null || req.getContent().isBlank()) {
            throw new IllegalArgumentException("content обязателен");
        }
        KbDocumentEntity doc = KbDocumentEntity.builder()
                .idUser(userId)
                .title(req.getTitle() == null || req.getTitle().isBlank() ? "Без названия" : req.getTitle())
                .content(req.getContent())
                .sourceRef(req.getSourceRef() == null ? "" : req.getSourceRef())
                .createdAt(Instant.now())
                .build();
        return kbDocumentRepository.save(doc);
    }

    public String search(Long userId, String query, int topK) {
        int k = Math.max(1, Math.min(topK <= 0 ? 5 : topK, 10));
        String q = query == null ? "" : query.trim();
        List<KbDocumentEntity> docs = q.isEmpty()
                ? kbDocumentRepository.findTop30ByIdUserOrderByCreatedAtDesc(userId)
                : kbDocumentRepository.search(userId, q);
        List<Map<String, Object>> hits = new ArrayList<>();
        for (int i = 0; i < Math.min(docs.size(), k); i++) {
            KbDocumentEntity d = docs.get(i);
            Map<String, Object> hit = new HashMap<>();
            hit.put("type", "kb");
            hit.put("id", d.getId());
            hit.put("title", d.getTitle());
            hit.put("source_ref", d.getSourceRef());
            hit.put("excerpt", d.getContent().length() > 1500
                    ? d.getContent().substring(0, 1500) + "…"
                    : d.getContent());
            hits.add(hit);
        }
        // также подмешиваем метрики подключений
        String metricsPart = integrationDataService.searchKbAndMetrics(userId, q, k);
        return "{\"kb_hits\":" + toJsonArray(hits) + ",\"metrics_part\":" + metricsPart + "}";
    }

    private String toJsonArray(List<Map<String, Object>> hits) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(hits);
        } catch (Exception e) {
            return "[]";
        }
    }
}
