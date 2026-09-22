package vitua.kotler.ai.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vitua.kotler.ai.dtos.IngestMetricsRequest;
import vitua.kotler.ai.dtos.UpsertIntegrationRequest;
import vitua.kotler.ai.entitys.IntegrationMetricEntity;
import vitua.kotler.ai.entitys.UserIntegrationEntity;
import vitua.kotler.ai.repository.IntegrationMetricRepository;
import vitua.kotler.ai.repository.UserIntegrationRepository;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class IntegrationDataService {

    private final UserIntegrationRepository integrationRepository;
    private final IntegrationMetricRepository metricRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public UserIntegrationEntity connect(Long userId, String source, UpsertIntegrationRequest req) {
        String src = normalizeSource(source);
        Instant now = Instant.now();
        UserIntegrationEntity entity = integrationRepository.findByIdUserAndSource(userId, src)
                .orElseGet(() -> UserIntegrationEntity.builder()
                        .idUser(userId)
                        .source(src)
                        .connectedAt(now)
                        .build());
        entity.setDisplayName(req.getDisplayName() != null && !req.getDisplayName().isBlank()
                ? req.getDisplayName() : src);
        entity.setStatus("connected");
        entity.setMetaJson(toJson(req.getMeta() != null ? req.getMeta() : Map.of()));
        entity.setUpdatedAt(now);
        if (entity.getConnectedAt() == null) {
            entity.setConnectedAt(now);
        }
        return integrationRepository.save(entity);
    }

    @Transactional
    public IntegrationMetricEntity ingestMetrics(Long userId, String source, IngestMetricsRequest req) {
        if (req == null || req.getPayload() == null || req.getPayload().isEmpty()) {
            throw new IllegalArgumentException("payload обязателен");
        }
        String src = normalizeSource(source);
        if (integrationRepository.findByIdUserAndSource(userId, src).isEmpty()) {
            UpsertIntegrationRequest auto = new UpsertIntegrationRequest();
            auto.setDisplayName(src);
            connect(userId, src, auto);
        }
        IntegrationMetricEntity row = IntegrationMetricEntity.builder()
                .idUser(userId)
                .source(src)
                .campaignId(req.getCampaignId())
                .periodFrom(req.getPeriodFrom())
                .periodTo(req.getPeriodTo())
                .payloadJson(toJson(req.getPayload()))
                .fetchedAt(Instant.now())
                .build();
        return metricRepository.save(row);
    }

    public List<UserIntegrationEntity> listIntegrations(Long userId) {
        return integrationRepository.findByIdUserOrderByUpdatedAtDesc(userId);
    }

    public List<IntegrationMetricEntity> latestMetrics(Long userId, String source) {
        if (source == null || source.isBlank()) {
            return metricRepository.findTop50ByIdUserOrderByFetchedAtDesc(userId);
        }
        return metricRepository.findTop20ByIdUserAndSourceOrderByFetchedAtDesc(userId, normalizeSource(source));
    }

    public String metricsForTool(Long userId, String campaignId, String dateRange) {
        List<IntegrationMetricEntity> rows = metricRepository.searchMetrics(userId, null, blankToNull(campaignId));
        if (rows.isEmpty()) {
            rows = metricRepository.findTop50ByIdUserOrderByFetchedAtDesc(userId);
        }
        if (rows.isEmpty()) {
            return "{\"found\":false,\"message\":\"Нет сохранённых метрик. Подключите кабинет и загрузите данные.\"}";
        }
        String rangeHint = dateRange == null ? "" : dateRange;
        StringBuilder sb = new StringBuilder();
        sb.append("{\"found\":true,\"date_range_hint\":").append(quote(rangeHint)).append(",\"items\":[");
        int n = Math.min(rows.size(), 10);
        for (int i = 0; i < n; i++) {
            IntegrationMetricEntity m = rows.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(m.getId()).append(',')
                    .append("\"source\":").append(quote(m.getSource())).append(',')
                    .append("\"campaign_id\":").append(quote(m.getCampaignId())).append(',')
                    .append("\"period_from\":").append(quote(m.getPeriodFrom() == null ? null : m.getPeriodFrom().toString())).append(',')
                    .append("\"period_to\":").append(quote(m.getPeriodTo() == null ? null : m.getPeriodTo().toString())).append(',')
                    .append("\"fetched_at\":").append(quote(m.getFetchedAt().toString())).append(',')
                    .append("\"payload\":").append(m.getPayloadJson())
                    .append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    public String searchKbAndMetrics(Long userId, String query, int topK) {
        int k = Math.max(1, Math.min(topK <= 0 ? 5 : topK, 10));
        Map<String, Object> out = new HashMap<>();
        out.put("query", query);
        // metrics snippets by keyword in JSON
        List<IntegrationMetricEntity> metrics = metricRepository.findTop50ByIdUserOrderByFetchedAtDesc(userId);
        List<Map<String, Object>> metricHits = new java.util.ArrayList<>();
        String q = query == null ? "" : query.toLowerCase();
        for (IntegrationMetricEntity m : metrics) {
            if (metricHits.size() >= k) break;
            String blob = (m.getSource() + " " + m.getCampaignId() + " " + m.getPayloadJson()).toLowerCase();
            if (q.isBlank() || blob.contains(q) || containsAnyToken(blob, q)) {
                Map<String, Object> hit = new HashMap<>();
                hit.put("type", "metrics");
                hit.put("source", m.getSource());
                hit.put("campaign_id", m.getCampaignId());
                hit.put("fetched_at", m.getFetchedAt().toString());
                hit.put("excerpt", excerpt(m.getPayloadJson(), 1200));
                metricHits.add(hit);
            }
        }
        out.put("metrics_hits", metricHits);
        return toJson(out);
    }

    private static boolean containsAnyToken(String blob, String q) {
        for (String t : q.split("\\s+")) {
            if (t.length() >= 3 && blob.contains(t)) return true;
        }
        return false;
    }

    private static String excerpt(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static String normalizeSource(String source) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source обязателен");
        }
        return source.trim().toLowerCase();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Невалидный JSON: " + e.getMessage());
        }
    }

    private static String quote(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
