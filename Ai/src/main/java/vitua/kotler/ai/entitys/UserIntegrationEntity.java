package vitua.kotler.ai.entitys;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "user_integrations", uniqueConstraints = @UniqueConstraint(columnNames = {"id_user", "source"}))
public class UserIntegrationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "user_integration_seq")
    @SequenceGenerator(name = "user_integration_seq", sequenceName = "user_integration_seq", allocationSize = 1)
    private Long id;

    @Column(name = "id_user", nullable = false)
    private Long idUser;

    /** metrika | gads | direct | ga | social | video | … */
    @Column(name = "source", nullable = false, length = 64)
    private String source;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "meta_json", nullable = false, columnDefinition = "text")
    private String metaJson;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
