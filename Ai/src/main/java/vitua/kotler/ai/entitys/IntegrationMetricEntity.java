package vitua.kotler.ai.entitys;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "integration_metrics")
public class IntegrationMetricEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "integration_metric_seq")
    @SequenceGenerator(name = "integration_metric_seq", sequenceName = "integration_metric_seq", allocationSize = 1)
    private Long id;

    @Column(name = "id_user", nullable = false)
    private Long idUser;

    @Column(name = "source", nullable = false, length = 64)
    private String source;

    @Column(name = "campaign_id", length = 128)
    private String campaignId;

    @Column(name = "period_from")
    private LocalDate periodFrom;

    @Column(name = "period_to")
    private LocalDate periodTo;

    /** Сырой JSON метрик (отчёт Метрики / Ads и т.д.) */
    @Column(name = "payload_json", nullable = false, columnDefinition = "text")
    private String payloadJson;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;
}
