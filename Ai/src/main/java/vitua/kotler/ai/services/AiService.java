package vitua.kotler.ai.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * DeepSeek Chat Completions + tools (RAG/metrics/calculate) + structured final_answer.
 * Точка замены модели: этот класс и env deepseek.*.
 */
@Service
@RequiredArgsConstructor
public class AiService {

    private final AiToolExecutor toolExecutor;
    private final ObjectMapper objectMapper;

    @Value("${deepseek.api.url:https://api.deepseek.com/chat/completions}")
    private String apiUrl;

    @Value("${deepseek.api.key}")
    private String apiKey;

    @Value("${deepseek.model:deepseek-chat}")
    private String model;

    private String systemPrompt;
    private List<Map<String, Object>> toolsSpec;

    @PostConstruct
    void init() throws Exception {
        ClassPathResource res = new ClassPathResource("prompts/marketer-system.txt");
        systemPrompt = StreamUtils.copyToString(res.getInputStream(), StandardCharsets.UTF_8);
        toolsSpec = buildTools();
    }

    /** Обратная совместимость тестов / вызовов без userId. */
    public String processMessage(String userMessage) {
        return processMessage(userMessage, null);
    }

    public String processMessage(String userMessage, Long userId) {
        if (apiKey == null || apiKey.isBlank() || apiKey.startsWith("ВАШ_") || "test-key".equals(apiKey)) {
            if ("test-key".equals(apiKey)) {
                return formatFallback("Тестовый режим: ключ DeepSeek не задан.", userMessage);
            }
            return "Не задан ключ DeepSeek. Укажите DEEPSEEK_API_KEY.";
        }

        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage == null ? "" : userMessage));

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey.trim());

        try {
            for (int step = 0; step < 8; step++) {
                Map<String, Object> body = new HashMap<>();
                body.put("model", model);
                body.put("messages", messages);
                body.put("tools", toolsSpec);
                body.put("tool_choice", "auto");

                ResponseEntity<Map> response = restTemplate.postForEntity(
                        apiUrl, new HttpEntity<>(body, headers), Map.class);
                Map<?, ?> respBody = response.getBody();
                if (respBody == null) {
                    return "Ошибка: пустой ответ DeepSeek.";
                }
                List<?> choices = (List<?>) respBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return "Ошибка: нет choices в ответе DeepSeek.";
                }
                Map<?, ?> choice = (Map<?, ?>) choices.get(0);
                Map<?, ?> message = (Map<?, ?>) choice.get("message");
                if (message == null) {
                    return "Ошибка: нет message в ответе DeepSeek.";
                }

                Object toolCallsObj = message.get("tool_calls");
                String content = message.get("content") == null ? null : String.valueOf(message.get("content"));

                if (toolCallsObj instanceof List<?> toolCalls && !toolCalls.isEmpty()) {
                    messages.add(assistantMessageWithTools(message));
                    for (Object tcObj : toolCalls) {
                        Map<?, ?> tc = (Map<?, ?>) tcObj;
                        String id = String.valueOf(tc.get("id"));
                        Map<?, ?> fn = (Map<?, ?>) tc.get("function");
                        String name = fn == null ? "" : String.valueOf(fn.get("name"));
                        String args = fn == null || fn.get("arguments") == null
                                ? "{}" : String.valueOf(fn.get("arguments"));

                        if ("final_answer".equals(name)) {
                            return renderFinalAnswer(args);
                        }
                        String result = userId == null
                                ? "{\"error\":\"user context missing\"}"
                                : toolExecutor.execute(userId, name, args);
                        Map<String, Object> toolMsg = new HashMap<>();
                        toolMsg.put("role", "tool");
                        toolMsg.put("tool_call_id", id);
                        toolMsg.put("content", result);
                        messages.add(toolMsg);
                    }
                    continue;
                }

                // Модель ответила текстом без tools — попросим final_answer ещё раз или вернём текст
                if (content != null && !content.isBlank()) {
                    return content;
                }
                return "Пустой ответ модели.";
            }
            return "Превышен лимит шагов tools. Уточните вопрос.";
        } catch (Exception e) {
            e.printStackTrace();
            return "Ошибка при обращении к DeepSeek API: " + e.getMessage();
        }
    }

    private Map<String, Object> assistantMessageWithTools(Map<?, ?> message) {
        Map<String, Object> copy = new HashMap<>();
        copy.put("role", "assistant");
        if (message.get("content") != null) {
            copy.put("content", message.get("content"));
        }
        copy.put("tool_calls", message.get("tool_calls"));
        return copy;
    }

    private String renderFinalAnswer(String argsJson) {
        try {
            JsonNode root = objectMapper.readTree(argsJson);
            StringBuilder sb = new StringBuilder();

            String summary = root.path("summary").asText("").trim();
            if (!summary.isBlank()) {
                sb.append("Кратко\n").append(summary).append("\n\n");
            }

            String analysis = root.path("analysis").asText("").trim();
            if (!analysis.isBlank()) {
                sb.append("Анализ\n").append(analysis).append("\n\n");
            }

            JsonNode recs = root.path("recommendations");
            if (recs.isArray() && !recs.isEmpty()) {
                sb.append("Рекомендации\n");
                int i = 1;
                for (JsonNode r : recs) {
                    String priority = switch (r.path("priority").asText("medium")) {
                        case "high" -> "высокий";
                        case "low" -> "низкий";
                        default -> "средний";
                    };
                    sb.append(i++).append(". [").append(priority).append("]\n");
                    sb.append("   Действие: ").append(r.path("action").asText("").trim()).append("\n");
                    sb.append("   Почему: ").append(r.path("rationale").asText("").trim()).append("\n");
                    String effect = r.path("expected_effect").asText("").trim();
                    if (!effect.isBlank() && !"null".equalsIgnoreCase(effect)) {
                        sb.append("   Эффект: ").append(effect).append("\n");
                    }
                    sb.append("\n");
                }
            }

            JsonNode sources = root.path("data_sources");
            if (sources.isArray() && !sources.isEmpty()) {
                sb.append("Источники данных\n");
                for (JsonNode s : sources) {
                    sb.append("• ")
                            .append(s.path("type").asText(""))
                            .append(" — ")
                            .append(s.path("reference").asText(""))
                            .append("\n");
                }
                sb.append("\n");
            }

            JsonNode questions = root.path("open_questions");
            if (questions.isArray() && !questions.isEmpty()) {
                sb.append("Что уточнить\n");
                for (JsonNode q : questions) {
                    String t = q.asText("").trim();
                    if (!t.isBlank()) sb.append("• ").append(t).append("\n");
                }
                sb.append("\n");
            }

            if (root.has("confidence") && !root.path("confidence").isNull()) {
                double c = root.path("confidence").asDouble();
                sb.append("Уверенность: ").append(String.format(java.util.Locale.US, "%.0f%%", c * 100));
            }

            return sb.toString().trim();
        } catch (Exception e) {
            return "Не удалось разобрать структурированный ответ. Попробуйте переформулировать вопрос.";
        }
    }

    private String formatFallback(String note, String userMessage) {
        return note + " Вопрос: " + (userMessage == null ? "" : userMessage);
    }

    private List<Map<String, Object>> buildTools() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(fn("search_kb", "Поиск по базе знаний и сохранённым метрикам пользователя",
                props(Map.of(
                        "query", prop("string", "поисковый запрос"),
                        "top_k", prop("integer", "сколько фрагментов вернуть")
                ), List.of("query"))));
        tools.add(fn("web_search", "Поиск внешней информации (может быть недоступен)",
                props(Map.of("query", prop("string", "запрос")), List.of("query"))));
        tools.add(fn("get_campaign_metrics", "Метрики кампаний из подключённой аналитики в БД",
                props(Map.of(
                        "campaign_id", prop("string", "id кампании или пусто"),
                        "date_range", prop("string", "период, например last_7d")
                ), List.of())));
        tools.add(fn("calculate", "Точный расчёт выражения",
                props(Map.of("expression", prop("string", "например (1000-200)/1000")), List.of("expression"))));
        tools.add(fn("final_answer", "Финальный структурированный ответ пользователю",
                finalAnswerParams()));
        return tools;
    }

    private Map<String, Object> finalAnswerParams() {
        Map<String, Object> recommendation = Map.of(
                "type", "object",
                "properties", Map.of(
                        "action", Map.of("type", "string"),
                        "priority", Map.of("type", "string", "enum", List.of("high", "medium", "low")),
                        "rationale", Map.of("type", "string"),
                        "expected_effect", Map.of("type", "string")
                ),
                "required", List.of("action", "priority", "rationale")
        );
        Map<String, Object> source = Map.of(
                "type", "object",
                "properties", Map.of(
                        "type", Map.of("type", "string", "enum", List.of("kb", "web", "metrics", "assumption")),
                        "reference", Map.of("type", "string")
                ),
                "required", List.of("type", "reference")
        );
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("summary", Map.of("type", "string"));
        properties.put("analysis", Map.of("type", "string"));
        properties.put("recommendations", Map.of("type", "array", "items", recommendation));
        properties.put("data_sources", Map.of("type", "array", "items", source));
        properties.put("open_questions", Map.of("type", "array", "items", Map.of("type", "string")));
        properties.put("confidence", Map.of("type", "number"));
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", List.of("summary", "analysis", "recommendations", "data_sources", "open_questions", "confidence"));
        return parameters;
    }

    private Map<String, Object> fn(String name, String description, Map<String, Object> parameters) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", name);
        function.put("description", description);
        function.put("parameters", parameters);
        return Map.of("type", "function", "function", function);
    }

    private Map<String, Object> props(Map<String, Object> properties, List<String> required) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        if (required != null && !required.isEmpty()) {
            parameters.put("required", required);
        }
        return parameters;
    }

    private Map<String, Object> prop(String type, String description) {
        return Map.of("type", type, "description", description);
    }
}
