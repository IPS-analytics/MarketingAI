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
@Table(name = "kb_documents")
public class KbDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "kb_document_seq")
    @SequenceGenerator(name = "kb_document_seq", sequenceName = "kb_document_seq", allocationSize = 1)
    private Long id;

    @Column(name = "id_user", nullable = false)
    private Long idUser;

    @Column(name = "title", nullable = false, length = 512)
    private String title;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "source_ref", nullable = false)
    private String sourceRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
