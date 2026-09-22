package vitua.kotler.ai.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import vitua.kotler.ai.config.SecurityUtils;
import vitua.kotler.ai.dtos.IngestMetricsRequest;
import vitua.kotler.ai.dtos.UpsertIntegrationRequest;
import vitua.kotler.ai.entitys.IntegrationMetricEntity;
import vitua.kotler.ai.entitys.UserIntegrationEntity;
import vitua.kotler.ai.services.IntegrationDataService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/integrations")
@RequiredArgsConstructor
public class IntegrationController {

    private final IntegrationDataService integrationDataService;
    private final SecurityUtils securityUtils;

    @GetMapping
    public List<UserIntegrationEntity> list() {
        return integrationDataService.listIntegrations(securityUtils.getCurrentUserId());
    }

    @PostMapping("/{source}/connect")
    public UserIntegrationEntity connect(
            @PathVariable String source,
            @RequestBody(required = false) UpsertIntegrationRequest body) {
        UpsertIntegrationRequest req = body == null ? new UpsertIntegrationRequest() : body;
        return integrationDataService.connect(securityUtils.getCurrentUserId(), source, req);
    }

    @PostMapping("/{source}/metrics")
    public Map<String, Object> ingestMetrics(
            @PathVariable String source,
            @RequestBody IngestMetricsRequest body) {
        IntegrationMetricEntity saved = integrationDataService.ingestMetrics(
                securityUtils.getCurrentUserId(), source, body);
        return Map.of(
                "id", saved.getId(),
                "source", saved.getSource(),
                "fetchedAt", saved.getFetchedAt().toString()
        );
    }

    @GetMapping("/{source}/metrics")
    public List<IntegrationMetricEntity> metrics(@PathVariable String source) {
        return integrationDataService.latestMetrics(securityUtils.getCurrentUserId(), source);
    }
}
