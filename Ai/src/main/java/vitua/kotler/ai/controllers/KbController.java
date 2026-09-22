package vitua.kotler.ai.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import vitua.kotler.ai.config.SecurityUtils;
import vitua.kotler.ai.dtos.KbDocumentRequest;
import vitua.kotler.ai.entitys.KbDocumentEntity;
import vitua.kotler.ai.services.KbService;

import java.util.Map;

@RestController
@RequestMapping("/api/kb")
@RequiredArgsConstructor
public class KbController {

    private final KbService kbService;
    private final SecurityUtils securityUtils;

    @PostMapping("/documents")
    public KbDocumentEntity add(@RequestBody KbDocumentRequest body) {
        return kbService.add(securityUtils.getCurrentUserId(), body);
    }

    @GetMapping("/search")
    public Map<String, Object> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "5") int topK) {
        String raw = kbService.search(securityUtils.getCurrentUserId(), q, topK);
        return Map.of("raw", raw);
    }
}
