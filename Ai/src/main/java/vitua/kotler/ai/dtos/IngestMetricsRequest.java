package vitua.kotler.ai.dtos;

import lombok.Data;

import java.time.LocalDate;
import java.util.Map;

@Data
public class IngestMetricsRequest {
    /** Опционально: id кампании / счётчика */
    private String campaignId;
    private LocalDate periodFrom;
    private LocalDate periodTo;
    /** Полный JSON отчёта */
    private Map<String, Object> payload;
}
