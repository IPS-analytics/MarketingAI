package vitua.kotler.ai.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Исполнение tools для маркетолог-ассистента (без вывода схемы пользователю).
 */
@Service
@RequiredArgsConstructor
public class AiToolExecutor {

    private final KbService kbService;
    private final IntegrationDataService integrationDataService;
    private final ObjectMapper objectMapper;

    public String execute(Long userId, String name, String argumentsJson) {
        try {
            JsonNode args = objectMapper.readTree(argumentsJson == null || argumentsJson.isBlank() ? "{}" : argumentsJson);
            return switch (name) {
                case "search_kb" -> {
                    String query = text(args, "query");
                    int topK = args.path("top_k").asInt(5);
                    yield kbService.search(userId, query, topK);
                }
                case "get_campaign_metrics" -> {
                    String campaignId = text(args, "campaign_id");
                    String dateRange = text(args, "date_range");
                    yield integrationDataService.metricsForTool(userId, campaignId, dateRange);
                }
                case "calculate" -> calculate(text(args, "expression"));
                case "web_search" ->
                        "{\"found\":false,\"message\":\"web_search пока не подключён. Используй search_kb и get_campaign_metrics, либо пометь данные как assumption.\"}";
                case "final_answer" -> argumentsJson == null ? "{}" : argumentsJson;
                default -> "{\"error\":\"unknown_tool\",\"name\":\"" + name + "\"}";
            };
        } catch (Exception e) {
            String msg = e.getMessage() == null ? "error" : e.getMessage().replace("\"", "'");
            return "{\"error\":\"" + msg + "\"}";
        }
    }

    private static String text(JsonNode args, String field) {
        JsonNode n = args.get(field);
        return n == null || n.isNull() ? "" : n.asText();
    }

    private String calculate(String expression) {
        if (expression == null || expression.isBlank()) {
            return "{\"error\":\"empty expression\"}";
        }
        String expr = expression.replace(" ", "");
        if (!expr.matches("[0-9+\\-*/().]+")) {
            return "{\"error\":\"allowed only digits and + - * / ( )\"}";
        }
        try {
            double result = evalExpr(expr);
            return "{\"expression\":\"" + expression.replace("\"", "'") + "\",\"result\":" + result + "}";
        } catch (Exception e) {
            return "{\"error\":\"calc_failed\",\"message\":\"" + e.getMessage().replace("\"", "'") + "\"}";
        }
    }

    private static double evalExpr(String expr) {
        return new Object() {
            int pos = -1;
            int ch;

            void next() {
                ch = (++pos < expr.length()) ? expr.charAt(pos) : -1;
            }

            boolean eat(int charToEat) {
                while (ch == ' ') next();
                if (ch == charToEat) {
                    next();
                    return true;
                }
                return false;
            }

            double parse() {
                next();
                double x = parseExpression();
                if (pos < expr.length()) throw new RuntimeException("Unexpected: " + (char) ch);
                return x;
            }

            double parseExpression() {
                double x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }

            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) x /= parseFactor();
                    else return x;
                }
            }

            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();
                double x;
                int start = pos;
                if (eat('(')) {
                    x = parseExpression();
                    if (!eat(')')) throw new RuntimeException("Missing ')'");
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') next();
                    x = Double.parseDouble(expr.substring(start, pos));
                } else {
                    throw new RuntimeException("Unexpected: " + (char) ch);
                }
                return x;
            }
        }.parse();
    }
}
