package vitua.kotler.ai.dtos;

import lombok.Data;

import java.util.Map;

@Data
public class UpsertIntegrationRequest {
    private String displayName;
    private Map<String, Object> meta;
}
