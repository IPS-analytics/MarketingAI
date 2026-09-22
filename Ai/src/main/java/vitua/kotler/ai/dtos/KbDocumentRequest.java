package vitua.kotler.ai.dtos;

import lombok.Data;

@Data
public class KbDocumentRequest {
    private String title;
    private String content;
    private String sourceRef;
}
