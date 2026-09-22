package vitua.kotler.ai.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vitua.kotler.ai.entitys.KbDocumentEntity;

import java.util.List;

public interface KbDocumentRepository extends JpaRepository<KbDocumentEntity, Long> {

    @Query("""
            select d from KbDocumentEntity d
            where d.idUser = :userId
              and (
                lower(d.title) like lower(concat('%', :q, '%'))
                or lower(d.content) like lower(concat('%', :q, '%'))
              )
            order by d.createdAt desc
            """)
    List<KbDocumentEntity> search(@Param("userId") Long userId, @Param("q") String q);

    List<KbDocumentEntity> findTop30ByIdUserOrderByCreatedAtDesc(Long idUser);
}
