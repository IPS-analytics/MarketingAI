package vitua.kotler.ai.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import vitua.kotler.ai.dtos.IngestMetricsRequest;
import vitua.kotler.ai.dtos.KbDocumentRequest;
import vitua.kotler.ai.dtos.UpsertIntegrationRequest;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class IntegrationRagSmokeTest {

    @Autowired
    IntegrationDataService integrationDataService;
    @Autowired
    KbService kbService;
    @Autowired
    AiToolExecutor toolExecutor;

    @Test
    void ingestAndToolsSeeMetrics() {
        Long userId = 42L;
        UpsertIntegrationRequest conn = new UpsertIntegrationRequest();
        conn.setDisplayName("Яндекс Метрика");
        integrationDataService.connect(userId, "metrika", conn);

        IngestMetricsRequest metrics = new IngestMetricsRequest();
        metrics.setCampaignId("counter-1");
        metrics.setPeriodFrom(LocalDate.now().minusDays(7));
        metrics.setPeriodTo(LocalDate.now());
        metrics.setPayload(Map.of(
                "visits", 12000,
                "bounceRate", 0.42,
                "goalReaches", 380,
                "spend", 95000
        ));
        integrationDataService.ingestMetrics(userId, "metrika", metrics);

        KbDocumentRequest doc = new KbDocumentRequest();
        doc.setTitle("Бриф");
        doc.setContent("Продукт: онлайн-школа маркетинга. ЦА: предприниматели.");
        kbService.add(userId, doc);

        String kb = toolExecutor.execute(userId, "search_kb", "{\"query\":\"метрика\",\"top_k\":3}");
        assertTrue(kb.contains("kb_hits") || kb.contains("metrics"));

        String m = toolExecutor.execute(userId, "get_campaign_metrics",
                "{\"campaign_id\":\"counter-1\",\"date_range\":\"last_7d\"}");
        assertTrue(m.contains("12000") || m.contains("found\":true"));

        String calc = toolExecutor.execute(userId, "calculate", "{\"expression\":\"(100-20)/100\"}");
        assertTrue(calc.contains("0.8"));
    }
}
